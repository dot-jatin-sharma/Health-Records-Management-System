-- HRMS Seed Data (Design Document Section 14.1)
-- Password hashes are PBKDF2WithHmacSHA256 (210,000 iterations) generated in Phase 2.
-- Default admin: admin / Admin@1234 (must_change_password = TRUE)
-- Demo accounts: dr_rao, dr_mehta, asha_k, ravi_s, meera_p / Demo@1234

USE hrms;

-- 1. Users
INSERT INTO users (user_id, username, password_hash, role, email, is_active, must_change_password) VALUES
  (1, 'admin',    'pbkdf2$210000$kX0AuaSXRnBY8JOdHt9QGA==$h3fWi8ipKORdhmJ7Nu0JltUbVXM4bDxEHqTxK4IMcdk=', 'ADMIN',   'admin@hrms.local',    TRUE, TRUE),
  (2, 'dr_rao',   'pbkdf2$210000$EBrhupol21PYJ0mX991nrg==$WyFGNKvdg32tOGrm4QbPfcqikVUHzljiAcLGVouKuOw=',  'DOCTOR',  'rao@hrms.local',      TRUE, FALSE),
  (3, 'dr_mehta', 'pbkdf2$210000$EBrhupol21PYJ0mX991nrg==$WyFGNKvdg32tOGrm4QbPfcqikVUHzljiAcLGVouKuOw=',  'DOCTOR',  'mehta@hrms.local',    TRUE, FALSE),
  (4, 'asha_k',   'pbkdf2$210000$EBrhupol21PYJ0mX991nrg==$WyFGNKvdg32tOGrm4QbPfcqikVUHzljiAcLGVouKuOw=',  'PATIENT', 'asha.k@example.com',  TRUE, FALSE),
  (5, 'ravi_s',   'pbkdf2$210000$EBrhupol21PYJ0mX991nrg==$WyFGNKvdg32tOGrm4QbPfcqikVUHzljiAcLGVouKuOw=',  'PATIENT', 'ravi.s@example.com',  TRUE, FALSE),
  (6, 'meera_p',  'pbkdf2$210000$EBrhupol21PYJ0mX991nrg==$WyFGNKvdg32tOGrm4QbPfcqikVUHzljiAcLGVouKuOw=',  'PATIENT', 'meera.p@example.com', TRUE, FALSE);

-- 2. Doctors
INSERT INTO doctors (doctor_id, user_id, full_name, specialization, license_number, phone) VALUES
  (1, 2, 'Dr. Rao',   'Cardiology',  'MED-1001', '+919800001001'),
  (2, 3, 'Dr. Mehta', 'Diabetology', 'MED-1002', '+919800001002');

-- 3. Patients
INSERT INTO patients (patient_id, patient_code, user_id, full_name, date_of_birth, gender, blood_group, phone, address, emergency_contact_name, emergency_contact_phone) VALUES
  (1, 'PAT-000001', 4, 'Asha Kumar',  '1981-04-12', 'FEMALE', 'B+', '+919811110001', '12 MG Road, Bengaluru',   'Vikram Kumar', '+919811110099'),
  (2, 'PAT-000002', 5, 'Ravi Shah',   '1975-09-03', 'MALE',   'O+', '+919811110002', '45 Park Street, Pune',    'Neha Shah',    '+919811110098'),
  (3, 'PAT-000003', 6, 'Meera Patel', '1992-01-25', 'FEMALE', 'A+', '+919811110003', '88 Lake View, Ahmedabad', 'Kiran Patel',  '+919811110097');

-- 4. Access Grants (asha_k -> both doctors; ravi_s -> dr_rao; meera_p -> none for T3)
INSERT INTO access_grants (grant_id, patient_id, doctor_id, grant_type, expires_at) VALUES
  (1, 1, 1, 'STANDARD', NULL),
  (2, 1, 2, 'STANDARD', NULL),
  (3, 2, 1, 'STANDARD', NULL);

-- 5. Visits & Diagnoses & Prescriptions
-- asha_k by dr_rao
INSERT INTO visits (visit_id, patient_id, doctor_id, visit_date, chief_complaint, temperature_c, bp_systolic, bp_diastolic, pulse, weight_kg, height_cm, observations) VALUES
  (1, 1, 1, '2026-11-02', 'Chest pain', 36.8, 128, 82, 76, 62.5, 160.0, 'ECG normal; epigastric tenderness noted');

INSERT INTO diagnoses (diagnosis_id, visit_id, description, icd_code, status) VALUES
  (1, 1, 'Gastritis', 'K29.7', 'ACTIVE');

-- asha_k by dr_mehta
INSERT INTO visits (visit_id, patient_id, doctor_id, visit_date, chief_complaint, temperature_c, bp_systolic, bp_diastolic, pulse, weight_kg, height_cm, observations) VALUES
  (2, 1, 2, '2026-10-20', 'Diabetes follow-up', 36.6, 124, 80, 72, 63.0, 160.0, 'Fasting glucose reviewed');

INSERT INTO diagnoses (diagnosis_id, visit_id, description, icd_code, status) VALUES
  (2, 2, 'Type 2 diabetes', 'E11', 'ACTIVE');

INSERT INTO prescriptions (prescription_id, visit_id, drug_name, dosage, frequency, start_date, end_date, instructions) VALUES
  (1, 2, 'Metformin', '500mg', 'twice daily', '2026-10-20', '2026-12-31', 'Take with meals');

-- ravi_s by dr_rao
INSERT INTO visits (visit_id, patient_id, doctor_id, visit_date, chief_complaint, temperature_c, bp_systolic, bp_diastolic, pulse, weight_kg, height_cm, observations) VALUES
  (3, 2, 1, '2026-11-10', 'Routine cardiac check', 36.7, 134, 86, 78, 76.0, 174.0, 'Mildly elevated BP');

INSERT INTO prescriptions (prescription_id, visit_id, drug_name, dosage, frequency, start_date, end_date, instructions) VALUES
  (2, 3, 'Amlodipine', '5mg', 'once daily', '2026-11-10', '2027-02-10', 'Take in the morning');

-- 6. Allergies (asha_k by dr_rao)
INSERT INTO allergies (allergy_id, patient_id, substance, reaction, severity, is_active, recorded_by) VALUES
  (1, 1, 'Penicillin', 'Skin rash and hives', 'SEVERE',   TRUE, 1),
  (2, 1, 'Peanuts',    'Swelling',            'MODERATE', TRUE, 1);

-- 7. Chronic Conditions (asha_k by dr_rao and dr_mehta)
INSERT INTO chronic_conditions (condition_id, patient_id, condition_name, diagnosed_date, is_active, remarks, recorded_by) VALUES
  (1, 1, 'Hypertension',    '2022-06-15', TRUE, 'Monitored at each visit', 1),
  (2, 1, 'Type 2 Diabetes', '2018-01-01', TRUE, 'On oral hypoglycemics',  2);

-- 8. Lab Results (asha_k by dr_mehta; ravi_s by dr_rao)
INSERT INTO lab_results (lab_id, patient_id, ordered_by, test_name, result_value, unit, ref_low, ref_high, test_date) VALUES
  (1, 1, 2, 'HbA1c',       '7.2', '%',     4.00, 5.60,   '2026-10-20'),
  (2, 2, 1, 'Lipid Panel', '195', 'mg/dL', 0.00, 200.00, '2026-11-10');

-- 9. Vaccinations (asha_k by dr_rao)
INSERT INTO vaccinations (vaccination_id, patient_id, vaccine_name, dose_number, date_given, next_due_date, administered_by) VALUES
  (1, 1, 'Tetanus', 1, '2023-05-10', '2033-05-10', 1);

-- 10. Doctor Notes (asha_k by dr_mehta, shared)
INSERT INTO doctor_notes (note_id, patient_id, doctor_id, visit_id, note_text, shared_with_patient) VALUES
  (1, 1, 2, 2, 'Continue diet control and 30 minutes daily walking.', TRUE);
