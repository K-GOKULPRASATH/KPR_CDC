import type { Designation, Role } from "@/modules/auth/types/auth.types";

export const INSTITUTIONAL_DOMAIN = "@kpriet.ac.in";
export const PLACEMENT_DEPARTMENT = "Placement";

const STUDENT_PATTERN = /^([0-9]{2})([a-z]{2,6})([0-9]{2,3})$/;
const STAFF_PATTERN = /^[a-z][a-z0-9-]*(?:\.[a-z0-9-]+)+$/;
const DEPT_OFFICE_PATTERN = /^[a-z]{2,20}$/;

const DEPARTMENT_CODE_MAP: Record<string, string> = {
  cs: "CSE",
  cse: "CSE",
  cb: "CSBS",
  csbs: "CSBS",
  ec: "ECE",
  ece: "ECE",
  ee: "EEE",
  eee: "EEE",
  it: "IT",
  me: "MECH",
  mech: "MECH",
  ce: "CIVIL",
  civil: "CIVIL",
  ad: "AI & DS",
  aids: "AI & DS",
  ai: "AI & ML",
  aiml: "AI & ML",
  bm: "BME",
  bme: "BME",
  ch: "CHEM",
  chem: "CHEM",
};

export const DESIGNATION_LABELS: Record<Designation, string> = {
  REGULAR_STUDENT: "Regular Student",
  LATERAL_STUDENT: "Lateral Entry Student",
  DEPARTMENT_COORDINATOR: "Department Coordinator",
  PLACEMENT_OFFICER: "Placement Officer",
  TECHNICAL_TRAINER: "Technical Trainer",
  DEPARTMENT_OFFICE: "Department Office",
  DIRECTOR_OF_PLACEMENT: "Director of Placement",
  PLATFORM_ADMIN: "Platform Administrator",
};

export const PLACEMENT_SUBROLES: ReadonlyArray<{
  value: Extract<Designation, "PLACEMENT_OFFICER" | "TECHNICAL_TRAINER">;
  label: string;
}> = [
  { value: "PLACEMENT_OFFICER", label: "Placement Officer" },
  { value: "TECHNICAL_TRAINER", label: "Technical Trainer" },
];

export interface LoginPortalOption {
  id: string;
  label: string;
  patternExample: string;
  scopeNote: string;
}

export const LOGIN_PORTAL_OPTIONS: ReadonlyArray<LoginPortalOption> = [
  {
    id: "regular-student",
    label: "Regular Student",
    patternExample: "23cb001@kpriet.ac.in",
    scopeNote: "Grouped by Department & Passing Year (e.g., CSBS · 2027)",
  },
  {
    id: "lateral-student",
    label: "Lateral Student",
    patternExample: "24cbl03@kpriet.ac.in",
    scopeNote: "Mapped to matching Department & Passing Year cohort (e.g., CSBS · 2027)",
  },
  {
    id: "staff",
    label: "Staff / Placement",
    patternExample: "gokulprasath.k@kpriet.ac.in",
    scopeNote: "Department Coordinator or Placement Officer / Technical Trainer",
  },
  {
    id: "department-office",
    label: "Department Office",
    patternExample: "aids@kpriet.ac.in",
    scopeNote: "Overall performance & oversight for that department only",
  },
  {
    id: "placement-director",
    label: "Director of Placement",
    patternExample: "placement@kpriet.ac.in",
    scopeNote: "Institution-wide Placement oversight",
  },
  {
    id: "admin",
    label: "Admin (Access Control)",
    patternExample: "admin@kpriet.ac.in",
    scopeNote: "Grant & revoke platform login access",
  },
];

export type ResolvedKprietEmail =
  | {
      valid: true;
      normalizedEmail: string;
      role: Role;
      designation: Designation;
      inferredDepartment: string;
      inferredPassingYear: number | null;
      departmentEditable: boolean;
      requiresPlacementSubRole: boolean;
      label: string;
      scopeSummary: string;
    }
  | {
      valid: false;
      reason: string;
    };

export function resolveKprietEmail(
  rawEmail: string,
  selectedDepartment = "",
  selectedDesignation?: Designation
): ResolvedKprietEmail {
  const normalizedEmail = rawEmail.trim().toLowerCase();
  if (!normalizedEmail) {
    return { valid: false, reason: "Email is required" };
  }
  if (!normalizedEmail.endsWith(INSTITUTIONAL_DOMAIN)) {
    return {
      valid: false,
      reason: "Use your institutional @kpriet.ac.in email address.",
    };
  }

  const localPart = normalizedEmail.slice(
    0,
    normalizedEmail.length - INSTITUTIONAL_DOMAIN.length
  );
  if (!localPart) {
    return { valid: false, reason: "Email must be a valid @kpriet.ac.in address." };
  }

  if (localPart === "admin") {
    return {
      valid: true,
      normalizedEmail,
      role: "ADMIN",
      designation: "PLATFORM_ADMIN",
      inferredDepartment: "Administration",
      inferredPassingYear: null,
      departmentEditable: false,
      requiresPlacementSubRole: false,
      label: "Platform Administrator",
      scopeSummary: "Full platform governance (grant & revoke user access)",
    };
  }

  if (localPart === "placement") {
    return {
      valid: true,
      normalizedEmail,
      role: "STAFF",
      designation: "DIRECTOR_OF_PLACEMENT",
      inferredDepartment: PLACEMENT_DEPARTMENT,
      inferredPassingYear: null,
      departmentEditable: false,
      requiresPlacementSubRole: false,
      label: "Director of Placement",
      scopeSummary: "Placement directorate & cross-department placement tracking",
    };
  }

  const studentMatch = STUDENT_PATTERN.exec(localPart);
  if (studentMatch) {
    const admissionYear = 2000 + Number.parseInt(studentMatch[1], 10);
    const code = studentMatch[2];
    const rollDigits = studentMatch[3];
    const isLateral =
      rollDigits.length === 2 ||
      (!DEPARTMENT_CODE_MAP[code] &&
        code.endsWith("l") &&
        code.length > 2 &&
        Boolean(DEPARTMENT_CODE_MAP[code.slice(0, -1)]));
    const passingYear = admissionYear + (isLateral ? 3 : 4);

    const baseCode =
      isLateral && code.endsWith("l") && !DEPARTMENT_CODE_MAP[code]
        ? code.slice(0, -1)
        : code;
    const dept = DEPARTMENT_CODE_MAP[baseCode] ?? baseCode.toUpperCase();
    const designation: Designation = isLateral
      ? "LATERAL_STUDENT"
      : "REGULAR_STUDENT";

    return {
      valid: true,
      normalizedEmail,
      role: "STUDENT",
      designation,
      inferredDepartment: dept,
      inferredPassingYear: passingYear,
      departmentEditable: !DEPARTMENT_CODE_MAP[baseCode],
      requiresPlacementSubRole: false,
      label: DESIGNATION_LABELS[designation],
      scopeSummary: `${dept} · Batch ${passingYear} cohort access & assessments`,
    };
  }

  if (STAFF_PATTERN.test(localPart)) {
    const trimmedDept = selectedDepartment.trim();
    const isPlacement =
      trimmedDept.toLowerCase() === PLACEMENT_DEPARTMENT.toLowerCase();
    const designation: Designation = isPlacement
      ? selectedDesignation === "TECHNICAL_TRAINER"
        ? "TECHNICAL_TRAINER"
        : "PLACEMENT_OFFICER"
      : "DEPARTMENT_COORDINATOR";

    return {
      valid: true,
      normalizedEmail,
      role: "STAFF",
      designation,
      inferredDepartment: trimmedDept,
      inferredPassingYear: null,
      departmentEditable: true,
      requiresPlacementSubRole: isPlacement,
      label: isPlacement
        ? `Placement Staff (${DESIGNATION_LABELS[designation]})`
        : "Department Staff / Coordinator",
      scopeSummary: isPlacement
        ? `Placement team (${DESIGNATION_LABELS[designation]})`
        : trimmedDept
          ? `${trimmedDept} department coordinator access`
          : "Select your department (or Placement) below",
    };
  }

  if (DEPT_OFFICE_PATTERN.test(localPart)) {
    const dept = DEPARTMENT_CODE_MAP[localPart] ?? localPart.toUpperCase();
    return {
      valid: true,
      normalizedEmail,
      role: "STAFF",
      designation: "DEPARTMENT_OFFICE",
      inferredDepartment: dept,
      inferredPassingYear: null,
      departmentEditable: false,
      requiresPlacementSubRole: false,
      label: `Department Office (${dept})`,
      scopeSummary: `Restricted to ${dept} department performance & oversight only`,
    };
  }

  return {
    valid: false,
    reason:
      "Email does not match @kpriet.ac.in student (23cs001 / 24cbl01), staff (name.initial), or department (deptname) formats.",
  };
}

export function describeUserScope(
  designation: Designation | undefined,
  department: string,
  passingYear?: number | null
): string {
  const cohortSuffix = passingYear ? ` · Batch ${passingYear}` : "";
  switch (designation) {
    case "REGULAR_STUDENT":
      return `Regular Student · ${department}${cohortSuffix}`;
    case "LATERAL_STUDENT":
      return `Lateral Entry Student · ${department}${cohortSuffix}`;
    case "DEPARTMENT_COORDINATOR":
      return `Department Coordinator · ${department} activities only`;
    case "PLACEMENT_OFFICER":
      return "Placement Officer · Placement Cell activities";
    case "TECHNICAL_TRAINER":
      return "Technical Trainer · Placement Cell training & assessments";
    case "DEPARTMENT_OFFICE":
      return `Department Office · ${department} department oversight only`;
    case "DIRECTOR_OF_PLACEMENT":
      return "Director of Placement · Institution-wide Placement oversight";
    case "PLATFORM_ADMIN":
      return "Platform Administrator · Access Governance";
    default:
      return `${department}${cohortSuffix}`;
  }
}
