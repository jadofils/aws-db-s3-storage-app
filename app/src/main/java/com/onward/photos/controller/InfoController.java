package com.onward.photos.controller;

import com.onward.photos.config.AppInfoProperties;
import com.onward.photos.config.StorageProperties;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The About page data (student name and lab name), plus which container answered. On Fargate the
 * host name contains the container's private IP, which shows its subnet and so its zone:
 * 10.20.10.x is the first zone, 10.20.11.x the second.
 */
@RestController
public class InfoController {

    private final AppInfoProperties info;
    private final StorageProperties storage;

    public InfoController(AppInfoProperties info, StorageProperties storage) {
        this.info = info;
        this.storage = storage;
    }

    @GetMapping("/api/info")
    public Map<String, String> info() {
        return Map.of(
                "studentName", info.studentName(),
                "labName", info.labName(),
                "applicationName", info.applicationName(),
                "region", System.getenv().getOrDefault("AWS_REGION", "local"),
                "storage", storage.mode(),
                "server", hostName());
    }

    private static String hostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException ex) {
            return "unknown";
        }
    }
}
