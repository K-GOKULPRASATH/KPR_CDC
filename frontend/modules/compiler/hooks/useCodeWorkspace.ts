"use client";

import { useCallback, useEffect, useState } from "react";
import { ApiError } from "@/modules/auth/types/auth.types";
import { compilerService } from "../services/compilerService";
import type {
  ProgrammingLanguage,
  RunCodeResponse,
  StudentCodingProblemDetailResponse,
  StudentSubmissionDetailResponse,
  StudentSubmissionSummaryResponse,
} from "../types/compiler.types";

const FALLBACK_TEMPLATES: Record<ProgrammingLanguage, string> = {
  JAVA: `import java.util.*;\n\npublic class Main {\n    public static void main(String[] args) {\n        Scanner sc = new Scanner(System.in);\n        // Write your solution here\n    }\n}\n`,
  CPP: `#include <iostream>\nusing namespace std;\n\nint main() {\n    ios::sync_with_stdio(false);\n    cin.tie(nullptr);\n    // Write your solution here\n    return 0;\n}\n`,
  PYTHON: `import sys\n\ndef solve():\n    data = sys.stdin.read().strip()\n    # Write your solution here\n\nif __name__ == "__main__":\n    solve()\n`,
  JAVASCRIPT: `const fs = require("fs");\nconst input = fs.readFileSync(0, "utf8").trim();\n// Write your solution here\n`,
};

export interface UseCodeWorkspaceState {
  problem: StudentCodingProblemDetailResponse | null;
  language: ProgrammingLanguage;
  code: string;
  customStdin: string;
  runResult: RunCodeResponse | null;
  latestSubmission: StudentSubmissionDetailResponse | null;
  submissions: StudentSubmissionSummaryResponse[];
  isLoading: boolean;
  isRunning: boolean;
  isSubmitting: boolean;
  error: string | null;
  actionError: string | null;
  selectLanguage: (lang: ProgrammingLanguage) => void;
  setCode: (code: string) => void;
  setCustomStdin: (stdin: string) => void;
  resetStarterCode: () => void;
  runCode: () => Promise<void>;
  submitCode: () => Promise<void>;
  inspectSubmission: (submissionId: string) => Promise<void>;
}

export function useCodeWorkspace(problemId: string): UseCodeWorkspaceState {
  const [problem, setProblem] =
    useState<StudentCodingProblemDetailResponse | null>(null);
  const [language, setLanguage] = useState<ProgrammingLanguage>("JAVA");
  const [codeByLanguage, setCodeByLanguage] = useState<
    Partial<Record<ProgrammingLanguage, string>>
  >({});
  const [customStdin, setCustomStdin] = useState("");
  const [runResult, setRunResult] = useState<RunCodeResponse | null>(null);
  const [latestSubmission, setLatestSubmission] =
    useState<StudentSubmissionDetailResponse | null>(null);
  const [submissions, setSubmissions] = useState<
    StudentSubmissionSummaryResponse[]
  >([]);
  const [isLoading, setIsLoading] = useState(true);
  const [isRunning, setIsRunning] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    Promise.all([
      compilerService.getStudentProblem(problemId),
      compilerService.listStudentProblemSubmissions(problemId),
    ])
      .then(([detail, history]) => {
        if (!active) return;
        setProblem(detail);
        setSubmissions(history);
        const initialLang = detail.allowedLanguages[0] ?? "JAVA";
        setLanguage(initialLang);

        const seeded: Partial<Record<ProgrammingLanguage, string>> = {};
        for (const lang of detail.allowedLanguages) {
          seeded[lang] =
            detail.starterCode[lang] || FALLBACK_TEMPLATES[lang];
        }
        setCodeByLanguage(seeded);
        setCustomStdin(detail.sampleTestCases[0]?.stdinInput ?? "");
        setError(null);
      })
      .catch((err: unknown) => {
        if (!active) return;
        if (err instanceof ApiError) {
          setError(err.detail || err.message);
        } else {
          setError("Unable to load coding problem workspace.");
        }
      })
      .finally(() => {
        if (active) setIsLoading(false);
      });

    return () => {
      active = false;
    };
  }, [problemId]);

  const code =
    codeByLanguage[language] ??
    problem?.starterCode[language] ??
    FALLBACK_TEMPLATES[language];

  const selectLanguage = useCallback((lang: ProgrammingLanguage) => {
    setLanguage(lang);
    setActionError(null);
  }, []);

  const setCode = useCallback(
    (nextCode: string) => {
      setCodeByLanguage((prev) => ({
        ...prev,
        [language]: nextCode,
      }));
    },
    [language]
  );

  const resetStarterCode = useCallback(() => {
    const template =
      problem?.starterCode[language] || FALLBACK_TEMPLATES[language];
    setCodeByLanguage((prev) => ({
      ...prev,
      [language]: template,
    }));
  }, [language, problem]);

  const runCode = useCallback(async () => {
    setIsRunning(true);
    setActionError(null);
    try {
      const result = await compilerService.runCode(problemId, {
        language,
        sourceCode: code,
        customStdin,
      });
      setRunResult(result);
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        setActionError(err.detail || err.message);
      } else {
        setActionError("Execution failed. Please retry in a moment.");
      }
    } finally {
      setIsRunning(false);
    }
  }, [problemId, language, code, customStdin]);

  const submitCode = useCallback(async () => {
    setIsSubmitting(true);
    setActionError(null);
    try {
      const detail = await compilerService.submitCode(problemId, {
        language,
        sourceCode: code,
      });
      setLatestSubmission(detail);
      const history = await compilerService.listStudentProblemSubmissions(
        problemId
      );
      setSubmissions(history);
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        setActionError(err.detail || err.message);
      } else {
        setActionError("Submission grading failed. Please retry in a moment.");
      }
    } finally {
      setIsSubmitting(false);
    }
  }, [problemId, language, code]);

  const inspectSubmission = useCallback(async (submissionId: string) => {
    setActionError(null);
    try {
      const detail = await compilerService.getMySubmissionDetail(submissionId);
      setLatestSubmission(detail);
    } catch (err: unknown) {
      if (err instanceof ApiError) {
        setActionError(err.detail || err.message);
      } else {
        setActionError("Unable to load submission details.");
      }
    }
  }, []);

  return {
    problem,
    language,
    code,
    customStdin,
    runResult,
    latestSubmission,
    submissions,
    isLoading,
    isRunning,
    isSubmitting,
    error,
    actionError,
    selectLanguage,
    setCode,
    setCustomStdin,
    resetStarterCode,
    runCode,
    submitCode,
    inspectSubmission,
  };
}
