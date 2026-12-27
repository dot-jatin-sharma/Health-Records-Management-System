package com.hrms.model;

public class DoctorRegistration {
    private String username;
    private char[] password;
    private String email;
    private String fullName;
    private String specialization;
    private String licenseNumber;
    private String phone;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public char[] getPassword() { return password; }
    public void setPassword(char[] password) { this.password = password; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
