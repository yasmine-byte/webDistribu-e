-- Candidature microservice - MySQL database
-- WARNING: drops and recreates the application table
CREATE DATABASE IF NOT EXISTS candidature_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE candidature_db;

DROP TABLE IF EXISTS application;

-- candidate_id and job_id point to other microservices: no foreign keys
CREATE TABLE application (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    application_date DATE          NOT NULL,
    motivation       VARCHAR(2000) NOT NULL,
    candidate_id     BIGINT        NOT NULL,
    job_id           BIGINT        NOT NULL,
    CONSTRAINT pk_application PRIMARY KEY (id),
    CONSTRAINT uk_application_candidate_job UNIQUE (candidate_id, job_id)
) ENGINE = InnoDB;

INSERT INTO application (application_date, motivation, candidate_id, job_id) VALUES
  ('2026-09-12', 'Two years of experience with Spring Boot and REST APIs.', 1, 1),
  ('2026-09-14', 'Passionate about front-end development with Angular.',    2, 2);
