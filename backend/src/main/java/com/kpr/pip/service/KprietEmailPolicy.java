package com.kpr.pip.service;

import com.kpr.pip.entity.Designation;
import com.kpr.pip.entity.Role;
import com.kpr.pip.exception.FieldValidationException;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Authoritative KPRIET institutional email-pattern resolver mapping {@code @kpriet.ac.in} addresses
 * to their {@link Role}, {@link Designation}, and canonical department scope.
 */
public final class KprietEmailPolicy {

    public static final String INSTITUTIONAL_DOMAIN = "@kpriet.ac.in";
    public static final String ADMIN_EMAIL = "admin@kpriet.ac.in";
    public static final String PLACEMENT_DIRECTOR_EMAIL = "placement@kpriet.ac.in";
    public static final String PLACEMENT_DEPARTMENT = "Placement";
    public static final String ADMIN_DEPARTMENT = "Administration";

    private static final Pattern STUDENT_PATTERN = Pattern.compile("^([0-9]{2})([a-z]{2,6})([0-9]{2,3})$");
    private static final Pattern STAFF_PATTERN = Pattern.compile("^[a-z][a-z0-9-]*(?:\\.[a-z0-9-]+)+$");
    private static final Pattern DEPT_OFFICE_PATTERN = Pattern.compile("^[a-z]{2,20}$");

    private static final Map<String, String> DEPARTMENT_CODE_MAP = Map.ofEntries(
        Map.entry("cs", "CSE"),
        Map.entry("cse", "CSE"),
        Map.entry("cb", "CSBS"),
        Map.entry("csbs", "CSBS"),
        Map.entry("ec", "ECE"),
        Map.entry("ece", "ECE"),
        Map.entry("ee", "EEE"),
        Map.entry("eee", "EEE"),
        Map.entry("it", "IT"),
        Map.entry("me", "MECH"),
        Map.entry("mech", "MECH"),
        Map.entry("ce", "CIVIL"),
        Map.entry("civil", "CIVIL"),
        Map.entry("ad", "AI & DS"),
        Map.entry("aids", "AI & DS"),
        Map.entry("ai", "AI & ML"),
        Map.entry("aiml", "AI & ML"),
        Map.entry("bm", "BME"),
        Map.entry("bme", "BME"),
        Map.entry("ch", "CHEM"),
        Map.entry("chem", "CHEM")
    );

    private KprietEmailPolicy() {
    }

    /**
     * Resolved identity attributes derived from an institutional email address and optional registration inputs.
     */
    public record ResolvedIdentity(
        String normalizedEmail,
        Role role,
        Designation designation,
        String department,
        Integer passingYear
    ) {
    }

    public static ResolvedIdentity resolveForRegistration(
        String rawEmail,
        String requestedDepartment,
        Designation requestedDesignation
    ) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new FieldValidationException("email", "Email is required");
        }

        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (!normalizedEmail.endsWith(INSTITUTIONAL_DOMAIN)) {
            throw new FieldValidationException(
                "email",
                "Use your institutional @kpriet.ac.in email address."
            );
        }

        String localPart = normalizedEmail.substring(0, normalizedEmail.length() - INSTITUTIONAL_DOMAIN.length());
        if (localPart.isEmpty()) {
            throw new FieldValidationException("email", "Email must be a valid @kpriet.ac.in address.");
        }

        if ("admin".equals(localPart)) {
            return new ResolvedIdentity(
                normalizedEmail,
                Role.ADMIN,
                Designation.PLATFORM_ADMIN,
                ADMIN_DEPARTMENT,
                null
            );
        }

        if ("placement".equals(localPart)) {
            return new ResolvedIdentity(
                normalizedEmail,
                Role.STAFF,
                Designation.DIRECTOR_OF_PLACEMENT,
                PLACEMENT_DEPARTMENT,
                null
            );
        }

        Matcher studentMatcher = STUDENT_PATTERN.matcher(localPart);
        if (studentMatcher.matches()) {
            int admissionYear = 2000 + Integer.parseInt(studentMatcher.group(1));
            String code = studentMatcher.group(2);
            String rollDigits = studentMatcher.group(3);
            boolean isLateral = isLateralCode(code, rollDigits);
            int passingYear = admissionYear + (isLateral ? 3 : 4);
            String baseCode = isLateral && code.endsWith("l") && !DEPARTMENT_CODE_MAP.containsKey(code)
                ? code.substring(0, code.length() - 1)
                : code;
            String department = resolveStudentDepartment(baseCode, requestedDepartment);
            return new ResolvedIdentity(
                normalizedEmail,
                Role.STUDENT,
                isLateral ? Designation.LATERAL_STUDENT : Designation.REGULAR_STUDENT,
                department,
                passingYear
            );
        }

        if (STAFF_PATTERN.matcher(localPart).matches()) {
            String trimmedDept = requestedDepartment != null ? requestedDepartment.trim() : "";
            if (trimmedDept.length() < 2 || trimmedDept.length() > 100) {
                throw new FieldValidationException(
                    "department",
                    "Department (2 to 100 characters) is required for staff registration."
                );
            }

            if (PLACEMENT_DEPARTMENT.equalsIgnoreCase(trimmedDept)) {
                if (requestedDesignation != Designation.PLACEMENT_OFFICER
                    && requestedDesignation != Designation.TECHNICAL_TRAINER) {
                    throw new FieldValidationException(
                        "designation",
                        "Select either Placement Officer or Technical Trainer for the Placement department."
                    );
                }
                return new ResolvedIdentity(
                    normalizedEmail,
                    Role.STAFF,
                    requestedDesignation,
                    PLACEMENT_DEPARTMENT,
                    null
                );
            }

            if (requestedDesignation != null && requestedDesignation != Designation.DEPARTMENT_COORDINATOR) {
                throw new FieldValidationException(
                    "designation",
                    "Department staff are registered as Department Coordinators."
                );
            }

            return new ResolvedIdentity(
                normalizedEmail,
                Role.STAFF,
                Designation.DEPARTMENT_COORDINATOR,
                canonicalizeDepartmentName(trimmedDept),
                null
            );
        }

        if (DEPT_OFFICE_PATTERN.matcher(localPart).matches()) {
            String department = DEPARTMENT_CODE_MAP.getOrDefault(
                localPart,
                localPart.toUpperCase(Locale.ROOT)
            );
            return new ResolvedIdentity(
                normalizedEmail,
                Role.STAFF,
                Designation.DEPARTMENT_OFFICE,
                department,
                null
            );
        }

        throw new FieldValidationException(
            "email",
            "Email does not match KPRIET student (23cs001 / 24cbl01), staff (name.initial), department (deptname), or admin patterns."
        );
    }

    private static boolean isLateralCode(String code, String rollDigits) {
        if (rollDigits.length() == 2) {
            return true;
        }
        // Handle 3-digit lateral patterns such as 24cbl001 where trailing 'l' is followed by a known dept prefix.
        return !DEPARTMENT_CODE_MAP.containsKey(code)
            && code.endsWith("l")
            && code.length() > 2
            && DEPARTMENT_CODE_MAP.containsKey(code.substring(0, code.length() - 1));
    }

    private static String resolveStudentDepartment(String baseCode, String requestedDepartment) {
        String mapped = DEPARTMENT_CODE_MAP.get(baseCode);
        if (mapped != null) {
            return mapped;
        }
        if (requestedDepartment != null && requestedDepartment.trim().length() >= 2) {
            return canonicalizeDepartmentName(requestedDepartment.trim());
        }
        return baseCode.toUpperCase(Locale.ROOT);
    }

    private static String canonicalizeDepartmentName(String rawDepartment) {
        String lower = rawDepartment.trim().toLowerCase(Locale.ROOT);
        if (PLACEMENT_DEPARTMENT.equalsIgnoreCase(lower)) {
            return PLACEMENT_DEPARTMENT;
        }
        return DEPARTMENT_CODE_MAP.getOrDefault(lower, rawDepartment.trim());
    }
}
