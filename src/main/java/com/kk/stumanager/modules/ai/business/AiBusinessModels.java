package com.kk.stumanager.modules.ai.business;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** AI-only projections: never add contact, account, household or attachment fields here. */
public final class AiBusinessModels {
    private AiBusinessModels() {}

    public record Scope(boolean all, Long collegeId, List<Long> classIds, Long userId) {
        public Scope(boolean all, Long collegeId, List<Long> classIds) {
            this(all, collegeId, classIds, null);
        }
    }

    @Data
    public static class Student {
        private Long studentId;
        private String studentNo;
        private String studentName;
        private String className;
        private String collegeName;
        private String buildingName;
        private String roomNo;
    }

    @Data
    public static class Leave {
        private String studentNo;
        private String studentName;
        private String className;
        private String leaveType;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String reason;
        private Integer status;
        private String statusText;
    }

    @Data
    public static class Discipline {
        private String studentNo;
        private String studentName;
        private LocalDateTime occurTime;
        private String description;
        private Integer eventStatus;
        private Integer discLevel;
        private LocalDate decisionDate;
        private Integer decisionStatus;
    }

    @Data
    public static class Award {
        private String studentNo;
        private String studentName;
        private String itemName;
        private String academicYear;
        private Integer itemType;
        private Integer status;
    }

    @Data
    public static class Application {
        private String studentNo;
        private String itemName;
        private String academicYear;
        private Integer status;
    }
}
