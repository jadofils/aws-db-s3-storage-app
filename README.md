# Onward Logistics: Delivery Photos application (Week 5, Lab 1)

Application repository: Java 21, Spring Boot 4, one container holding the API and the browser UI. The AWS infrastructure lives in a separate repository: [database-storage-s3-cloud](https://github.com/jadofils/database-storage-s3-cloud).

## What it does

- **Upload** a delivery photo (JPEG, PNG or WebP, up to 10 MB) with its title, description, delivery reference, city and uploader.
- **Gallery** of uploaded photos with their details, newest first.
- **Delete** a photo, then **restore** it from *Recently deleted*.
- **About** page with my full name and the lab name.

## Where things are kept

| What | In AWS | On a laptop / in tests |
| --- | --- | --- |
| Photo files | Private S3 bucket (`STORAGE_MODE=s3`, `PHOTOS_BUCKET`) | A local folder (`./data/photos`) |
| Photo details | RDS for PostgreSQL. The password is read from Secrets Manager (`DB_SECRET_ARN`) | In-memory H2 database |
| AWS credentials | The ECS task role. There are none in code, images or Git | Not needed |

The photo files are never stored in the database. Each row keeps the photo's S3 key and version, which is the link between the two ([V1__create_photo.sql](app/src/main/resources/db/migration/V1__create_photo.sql)). Photos are only ever served by the app at `/api/photos/<id>/image`, so the browser never learns where they are stored.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/photos` | Gallery |
| GET | `/api/photos/deleted` | Recently deleted |
| POST | `/api/photos` | Upload (multipart: `file`, `title`, `description`, `deliveryReference`, `city`, `uploadedBy`) |
| GET | `/api/photos/{id}/image` | The photo, `Cache-Control: public, max-age=86400` (cached by CloudFront) |
| DELETE | `/api/photos/{id}` | Delete (recoverable) |
| POST | `/api/photos/{id}/restore` | Restore |
| GET | `/api/info` | Student name, lab name, Region, answering container |
| GET | `/health` | Load balancer health check |

## Code layout

```
app/src/main/java/com/onward/photos/
  controller/   HTTP endpoints (PhotoController, InfoController, HealthController)
  service/      PhotoService: keeps the file in storage and its row in the database in step
  repository/   PhotoRepository: plain SQL with JdbcClient
  storage/      PhotoStorage interface; S3PhotoStorage (AWS) and LocalPhotoStorage (laptop/tests)
  database/     DatabaseConfig + SecretsManagerDataSource: password from Secrets Manager, survives rotation
  config/       Typed settings from application.properties
  dto/, model/, exception/
app/src/main/resources/
  db/migration/ Flyway scripts (the only way the schema changes)
  static/       Browser UI (gallery, upload, about)
```

## Run it locally

```bash
cd app
mvn spring-boot:run          # http://localhost:8080, H2 database, photos in ./data/photos
mvn verify                   # tests: upload -> gallery -> view -> delete -> restore, and password rotation
```

## CI/CD

| Workflow | When | What |
| --- | --- | --- |
| [ci.yml](.github/workflows/ci.yml) | Every pull request, and on main as the first job of build-and-push | gitleaks (full history), OIDC-only check, no DB password in config, `mvn verify` |
| [build-and-push.yml](.github/workflows/build-and-push.yml) | Every push to main, or manually | Runs CI; if it passes, signs in with **OIDC**, builds the image, pushes the immutable `sha-<commit>` tag to ECR `onward-dev-photos` |

Repository **variables** (not secrets): `AWS_ROLE_ARN` (output of `onward-dev-photos-registry`) and `AWS_REGION=eu-west-1`.

To **release** a version, put the pushed `sha-<commit>` tag in `ImageTag` in the infrastructure repository's `infrastructure/deployments/dev/6-service.yaml` and merge. Git sync then rolls it out.
