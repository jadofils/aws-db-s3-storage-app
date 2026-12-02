package com.onward.photos.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * The client's checks, run against the real application with an in-memory database and a
 * temporary folder instead of RDS and S3: upload -> gallery -> view -> delete -> restore.
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext
class PhotoApiIntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4};

    @TempDir
    static Path photoDir;

    @DynamicPropertySource
    static void storage(DynamicPropertyRegistry registry) {
        registry.add("app.storage.mode", () -> "local");
        registry.add("app.storage.local-directory", () -> photoDir.toString());
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void uploadedPhotoAppearsInGalleryAndCanBeDeletedAndRestored() throws Exception {
        String body = mvc.perform(multipart("/api/photos")
                        .file(new MockMultipartFile("file", "door.png", "image/png", PNG))
                        .param("title", "Left at front door")
                        .param("description", "Handed to the receptionist")
                        .param("deliveryReference", "onw-10234")
                        .param("city", "Lagos")
                        .param("uploadedBy", "Ama"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Left at front door"))
                .andExpect(jsonPath("$.deliveryReference").value("ONW-10234"))
                .andExpect(jsonPath("$.objectKey").doesNotExist())   // storage location is never exposed
                .andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(body, "$.id");

        // The gallery shows it with its details.
        mvc.perform(get("/api/photos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].description").value("Handed to the receptionist"))
                .andExpect(jsonPath("$[0].imageUrl").value("/api/photos/" + id + "/image"));

        // The photo is served by the application, with a cache header for CloudFront.
        mvc.perform(get("/api/photos/{id}/image", id))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "max-age=86400, public"))
                .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"))   // no embedding on other sites
                .andExpect(content().bytes(PNG));

        // Delete: gone from the gallery and no longer served, but listed as recoverable (with no link).
        mvc.perform(delete("/api/photos/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/photos")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/photos/deleted"))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].imageUrl").doesNotExist());
        mvc.perform(get("/api/photos/{id}/image", id)).andExpect(status().isNotFound());

        // Restore: back in the gallery with the same bytes.
        mvc.perform(post("/api/photos/{id}/restore", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deletedAt").doesNotExist());
        mvc.perform(get("/api/photos")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/photos/{id}/image", id)).andExpect(content().bytes(PNG));
    }

    @Test
    void rejectsFilesThatAreNotPhotos() throws Exception {
        mvc.perform(multipart("/api/photos")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                        .param("title", "Not a photo")
                        .param("deliveryReference", "ONW-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Only JPEG, PNG and WebP photos are accepted."));
    }

    @Test
    void requiresTitle() throws Exception {
        mvc.perform(multipart("/api/photos")
                        .file(new MockMultipartFile("file", "door.png", "image/png", PNG))
                        .param("deliveryReference", "ONW-1"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownPhotoIsNotFound() throws Exception {
        mvc.perform(get("/api/photos/{id}/image", "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/photos/not-a-uuid/image")).andExpect(status().isNotFound());
    }

    @Test
    void aboutShowsStudentAndLab() throws Exception {
        mvc.perform(get("/api/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Jado Fils SEZIKEYE"))
                .andExpect(jsonPath("$.labName").value("Week 5 Lab 1 - Storing and Serving Delivery Photos"));
    }

    @Test
    void healthIsUp() throws Exception {
        mvc.perform(get("/health")).andExpect(jsonPath("$.status").value("UP"));
    }
}
