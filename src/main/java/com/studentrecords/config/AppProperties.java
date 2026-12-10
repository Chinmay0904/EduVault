package com.studentrecords.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Binds the {@code app.*} configuration namespace. */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Admin admin = new Admin();
    /** When blank, teacher self-registration is closed. */
    private String teacherSignupCode = "";
    private boolean seedDemoData;
    private int demoDataSize = 5000;
    private final Benchmark benchmark = new Benchmark();
    private final Export export = new Export();

    public static class Admin {
        private String email = "admin@campus.edu";
        private String password = "";

        public String getEmail() {
            return email;
        }

        public void setEmail(String email) {
            this.email = email;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }

    public static class Benchmark {
        private boolean enabled;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    public static class Export {
        private int maxRows = 20000;

        public int getMaxRows() {
            return maxRows;
        }

        public void setMaxRows(int maxRows) {
            this.maxRows = maxRows;
        }
    }

    public Admin getAdmin() {
        return admin;
    }

    public String getTeacherSignupCode() {
        return teacherSignupCode;
    }

    public void setTeacherSignupCode(String teacherSignupCode) {
        this.teacherSignupCode = teacherSignupCode;
    }

    public boolean isSeedDemoData() {
        return seedDemoData;
    }

    public void setSeedDemoData(boolean seedDemoData) {
        this.seedDemoData = seedDemoData;
    }

    public int getDemoDataSize() {
        return demoDataSize;
    }

    public void setDemoDataSize(int demoDataSize) {
        this.demoDataSize = demoDataSize;
    }

    public Benchmark getBenchmark() {
        return benchmark;
    }

    public Export getExport() {
        return export;
    }
}
