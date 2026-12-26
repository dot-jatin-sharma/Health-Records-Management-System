-- HRMS MySQL 8 Schema
-- Safe to re-run: uses IF NOT EXISTS for the database and all 13 tables.
CREATE DATABASE IF NOT EXISTS hrms CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE hrms;

CREATE TABLE IF NOT EXISTS users (
  user_id INT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(30) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('ADMIN','DOCTOR','PATIENT') NOT NULL,
  email VARCHAR(100) NOT NULL UNIQUE,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  must_change_password BOOLEAN NOT NULL DEFAULT FALSE,
  failed_attempts INT NOT NULL DEFAULT 0,
  locked_until DATETIME NULL,
  last_login DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_users_failed_attempts CHECK (failed_attempts >= 0)
) ENGINE=InnoDB;

-- Matching users.role = 'PATIENT' is enforced by the Java service layer before insert.
CREATE TABLE IF NOT EXISTS patients (
  patient_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_code VARCHAR(15) NOT NULL UNIQUE,
  user_id INT NOT NULL UNIQUE,
  full_name VARCHAR(100) NOT NULL,
  date_of_birth DATE NOT NULL,
  gender ENUM('MALE','FEMALE','OTHER') NOT NULL,
  blood_group ENUM('A+','A-','B+','B-','AB+','AB-','O+','O-','UNKNOWN') NOT NULL DEFAULT 'UNKNOWN',
  phone VARCHAR(16) NOT NULL,
  address VARCHAR(255) NULL,
  emergency_contact_name VARCHAR(100) NULL,
  emergency_contact_phone VARCHAR(16) NULL,
  FOREIGN KEY (user_id) REFERENCES users(user_id),
  INDEX idx_patient_name (full_name),
  INDEX idx_patient_phone (phone)
) ENGINE=InnoDB;

-- Matching users.role = 'DOCTOR' is enforced by the Java service layer before insert.
CREATE TABLE IF NOT EXISTS doctors (
  doctor_id INT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NOT NULL UNIQUE,
  full_name VARCHAR(100) NOT NULL,
  specialization VARCHAR(100) NOT NULL,
  license_number VARCHAR(50) NOT NULL UNIQUE,
  phone VARCHAR(16) NULL,
  FOREIGN KEY (user_id) REFERENCES users(user_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS access_grants (
  grant_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  doctor_id INT NOT NULL,
  grant_type ENUM('STANDARD','EMERGENCY') NOT NULL DEFAULT 'STANDARD',
  reason VARCHAR(255) NULL,
  granted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at DATETIME NULL, -- NULL means the grant never expires (active until revoked)
  revoked_at DATETIME NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(doctor_id),
  INDEX idx_grant_pair (patient_id, doctor_id),
  CONSTRAINT chk_emergency_reason CHECK (
    grant_type <> 'EMERGENCY' OR (reason IS NOT NULL AND CHAR_LENGTH(TRIM(reason)) >= 10)
  )
) ENGINE=InnoDB;

-- Physiological vitals ranges (temperature, BP, pulse, weight, height) are enforced by Validator.validateVitals in Java.
CREATE TABLE IF NOT EXISTS visits (
  visit_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  doctor_id INT NOT NULL,
  visit_date DATE NOT NULL,
  chief_complaint VARCHAR(255) NOT NULL,
  temperature_c DECIMAL(4,1) NULL,
  bp_systolic INT NULL,
  bp_diastolic INT NULL,
  pulse INT NULL,
  weight_kg DECIMAL(5,1) NULL,
  height_cm DECIMAL(5,1) NULL,
  observations TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(doctor_id),
  INDEX idx_visit_patient_date (patient_id, visit_date),
  INDEX idx_visit_doctor (doctor_id),
  UNIQUE INDEX idx_visit_id_patient (visit_id, patient_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS diagnoses (
  diagnosis_id INT AUTO_INCREMENT PRIMARY KEY,
  visit_id INT NOT NULL,
  description VARCHAR(255) NOT NULL,
  icd_code VARCHAR(10) NULL,
  status ENUM('ACTIVE','RESOLVED') NOT NULL DEFAULT 'ACTIVE',
  FOREIGN KEY (visit_id) REFERENCES visits(visit_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS prescriptions (
  prescription_id INT AUTO_INCREMENT PRIMARY KEY,
  visit_id INT NOT NULL,
  drug_name VARCHAR(100) NOT NULL,
  dosage VARCHAR(50) NOT NULL,
  frequency VARCHAR(50) NOT NULL,
  start_date DATE NOT NULL,
  end_date DATE NULL,
  instructions VARCHAR(255) NULL,
  FOREIGN KEY (visit_id) REFERENCES visits(visit_id),
  CONSTRAINT chk_rx_dates CHECK (end_date IS NULL OR end_date >= start_date)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS allergies (
  allergy_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  substance VARCHAR(100) NOT NULL,
  reaction VARCHAR(255) NULL,
  severity ENUM('MILD','MODERATE','SEVERE') NOT NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  recorded_by INT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (recorded_by) REFERENCES doctors(doctor_id),
  INDEX idx_allergy_patient (patient_id, recorded_by)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS chronic_conditions (
  condition_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  condition_name VARCHAR(100) NOT NULL,
  diagnosed_date DATE NULL,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  remarks VARCHAR(255) NULL,
  recorded_by INT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (recorded_by) REFERENCES doctors(doctor_id),
  INDEX idx_condition_patient (patient_id, recorded_by)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS lab_results (
  lab_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  ordered_by INT NOT NULL,
  test_name VARCHAR(100) NOT NULL,
  result_value VARCHAR(50) NOT NULL,
  unit VARCHAR(20) NULL,
  ref_low DECIMAL(10,2) NULL,
  ref_high DECIMAL(10,2) NULL,
  test_date DATE NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (ordered_by) REFERENCES doctors(doctor_id),
  INDEX idx_lab_patient (patient_id, ordered_by, test_date),
  CONSTRAINT chk_lab_ref_range CHECK (ref_low IS NULL OR ref_high IS NULL OR ref_low <= ref_high)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS vaccinations (
  vaccination_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  vaccine_name VARCHAR(100) NOT NULL,
  dose_number INT NOT NULL DEFAULT 1,
  date_given DATE NOT NULL,
  next_due_date DATE NULL,
  administered_by INT NOT NULL,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (administered_by) REFERENCES doctors(doctor_id),
  INDEX idx_vacc_patient (patient_id, administered_by),
  CONSTRAINT chk_vacc_dose CHECK (dose_number >= 1)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS doctor_notes (
  note_id INT AUTO_INCREMENT PRIMARY KEY,
  patient_id INT NOT NULL,
  doctor_id INT NOT NULL,
  visit_id INT NULL,
  note_text TEXT NOT NULL,
  shared_with_patient BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  FOREIGN KEY (doctor_id) REFERENCES doctors(doctor_id),
  FOREIGN KEY (visit_id, patient_id) REFERENCES visits(visit_id, patient_id),
  INDEX idx_note_patient (patient_id, doctor_id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS audit_log (
  log_id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id INT NULL,
  patient_id INT NULL,
  action VARCHAR(50) NOT NULL,
  entity_type VARCHAR(50) NULL,
  entity_id INT NULL,
  details TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (user_id) REFERENCES users(user_id),
  FOREIGN KEY (patient_id) REFERENCES patients(patient_id),
  INDEX idx_audit_patient (patient_id, created_at),
  INDEX idx_audit_user (user_id, created_at),
  INDEX idx_audit_action (action)
) ENGINE=InnoDB;
