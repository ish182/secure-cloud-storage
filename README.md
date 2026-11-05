# Secure Cloud Storage System

A full-stack cloud storage application that allows users to securely upload, store, manage, and share files with other registered users using permission-based access control.

## Features

* User registration and login
* JWT-based authentication
* Secure file upload
* Cloud-based file storage using Amazon S3
* File metadata management using MySQL
* File sharing between registered users
* Permission-based file access
* File permissions:

  * READ
  * DOWNLOAD
  * UPLOAD
  * UPDATE
* File versioning
* Chunk-based file upload and merging
* Public file links
* File deletion and unsharing
* Role-based user management

## Tech Stack

### Frontend

* HTML
* CSS

### Backend

* Java 17
* Spring Boot
* Spring Security
* JWT
* REST APIs
* Spring Data JPA
* Hibernate

### Database and Storage

* MySQL — stores structured file metadata, users, permissions, and relationships
* Amazon S3 — stores the actual uploaded files

### Build Tool

* Maven

## Architecture

```text
                ┌──────────────┐
                │    React     │
                │   Frontend   │
                └──────┬───────┘
                       │
                    REST API
                       │
                       ▼
                ┌──────────────┐
                │ Spring Boot  │
                │  Controller  │
                └──────┬───────┘
                       │
                       ▼
                ┌──────────────┐
                │   Service    │
                │    Layer     │
                └──────┬───────┘
                       │
             ┌─────────┴─────────┐
             ▼                   ▼
      ┌──────────────┐    ┌──────────────┐
      │ JPA/Hibernate│    │  Amazon S3   │
      │    + MySQL   │    │ File Storage │
      └──────────────┘    └──────────────┘
```

## Storage Design

The application separates file storage from file metadata.

### Amazon S3

The actual file content is stored in an Amazon S3 bucket.

```text
resume.pdf
    |
    v
Amazon S3
    |
    v
Actual file content
```

### MySQL

MySQL stores the metadata associated with the file, including:

* File name
* Original file name
* S3 file path
* Upload time
* Version
* File owner
* Public link
* File permissions

This allows the application to keep structured information about files while using S3 for object storage.

## Authentication and Authorization

The application uses Spring Security and JWT for authentication.

### Authentication

After successful login, the backend generates a JWT. The token is used to authenticate the user's subsequent requests.

### Authorization

File-level authorization is handled using the `FilePermission` entity.

A user can be granted one or more permissions for a specific file:

```text
READ
DOWNLOAD
UPLOAD
UPDATE
```

For example:

```text
User A
   |
   | owns
   v
resume.pdf
   |
   | shared with
   v
User B
   |
   └── READ + DOWNLOAD
```

User B can perform only the operations allowed by the permissions granted to them.

The file itself is not duplicated when it is shared.

## File Sharing

A file owner can share a file with another registered user using their email address.

The application:

1. Identifies the target user using their email.
2. Identifies the file owned by the current user.
3. Creates or updates a `FilePermission` record.
4. Stores the permissions granted to the target user.
5. Allows the target user to perform operations according to those permissions.

## File Versioning

When a file is updated:

1. The new version is uploaded to Amazon S3.
2. The version number is incremented.
3. A new `FileEntity` record is created for the updated file.
4. The previous S3 object is removed.

The current implementation therefore provides version information in the database, but does not maintain complete recoverable file history in S3.

## Database Relationships

The main entities are:

### User

Stores user information such as:

* ID
* Username
* Email
* Password
* Role

### FileEntity

Stores file metadata and maintains the relationship between a file and its owner.

### FilePermission

Connects a specific user with a specific file and stores the permissions granted to that user.

Conceptually:

```text
User
 |
 └──────< FileEntity
              |
              └──────< FilePermission >────── User
```

## Project Structure

```text
secure-cloud-storage/
|
├── backend/
│   ├── src/
│   ├── pom.xml
│   └── ...
│
└── frontend/
    ├── src/
    ├── package.json
    └── ...
```

## Configuration

The backend requires the following configuration:

* MySQL database
* Amazon S3 bucket
* AWS region
* AWS credentials
* JWT/security configuration

AWS credentials should be provided through environment variables rather than committed to the repository.

Example:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/cloud_storage
spring.datasource.username=root
spring.datasource.password=your_password

aws.accessKey=${AWS_ACCESS_KEY}
aws.secretKey=${AWS_SECRET_KEY}
aws.region=ap-south-1
aws.bucketName=your_bucket_name
```

## Running the Project

### Backend

Navigate to the backend directory and run:

```bash
./mvnw spring-boot:run
```

On Windows:

```bash
mvnw.cmd spring-boot:run
```

### Frontend

Navigate to the frontend directory and install dependencies:

```bash
npm install
```

Then start the development server:

```bash
npm start
```

## Future Improvements

* Enforce unique email addresses at the database level.
* Maintain complete file version history instead of deleting previous S3 objects.
* Preserve the original file owner when a shared user updates a file.
* Improve consistency handling between MySQL and Amazon S3.
* Add production database migration management using tools such as Flyway or Liquibase.
* Add more comprehensive automated testing.

## Project

**Secure Cloud Storage System**

A full-stack cloud storage solution built using React, Spring Boot, MySQL, Hibernate, Spring Security, JWT, and Amazon S3.
