"use client";

import { useState, type KeyboardEvent } from "react";

interface CodeEditorProps {
  id?: string;
  value: string;
  onChange: (nextValue: string) => void;
  languageLabel: string;
  disabled?: boolean;
  onReset?: () => void;
}

/**
 * Accessible, zero-dependency monospace code editor with configurable Tab indentation
 * and Escape focus escape for keyboard-only navigation.
 */
export function CodeEditor({
  id = "compiler-source-editor",
  value,
  onChange,
  languageLabel,
  disabled = false,
  onReset,
}: CodeEditorProps) {
  const [captureTab, setCaptureTab] = useState(true);

  const handleKeyDown = (event: KeyboardEvent<HTMLTextAreaElement>) => {
    if (event.key === "Escape") {
      setCaptureTab(false);
      return;
    }

    if (event.key === "Tab" && captureTab) {
      event.preventDefault();
      const target = event.currentTarget;
      const start = target.selectionStart;
      const end = target.selectionEnd;
      const next =
        value.slice(0, start) + "    " + value.slice(end);
      onChange(next);

      requestAnimationFrame(() => {
        target.selectionStart = start + 4;
        target.selectionEnd = start + 4;
      });
    }
  };

  return (
    <div className="flex flex-col rounded-lg border border-slate-300 bg-white">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-slate-200 bg-slate-50 px-3 py-2 text-xs text-slate-700">
        <div className="flex items-center gap-2">
          <label htmlFor={id} className="font-semibold text-slate-900">
            Source Editor ({languageLabel})
          </label>
          <span className="text-slate-500">
            {captureTab
              ? "Tab inserts 4 spaces (press Esc to release focus)"
              : "Tab moves focus normally"}
          </span>
        </div>
        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => setCaptureTab((prev) => !prev)}
            aria-pressed={captureTab}
            className="rounded border border-slate-300 bg-white px-2 py-1 font-medium text-slate-700 hover:bg-slate-100 focus:outline-none focus:ring-2 focus:ring-slate-500"
          >
            {captureTab ? "Tab: Indent" : "Tab: Navigate"}
          </button>
          {onReset ? (
            <button
              type="button"
              onClick={onReset}
              disabled={disabled}
              className="rounded border border-slate-300 bg-white px-2 py-1 font-medium text-slate-700 hover:bg-slate-100 disabled:opacity-50 focus:outline-none focus:ring-2 focus:ring-slate-500"
            >
              Reset Starter
            </button>
          ) : null}
        </div>
      </div>

      <textarea
        id={id}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        onKeyDown={handleKeyDown}
        disabled={disabled}
        spellCheck={false}
        autoCapitalize="off"
        autoComplete="off"
        autoCorrect="off"
        rows={18}
        aria-label={`Code editor for ${languageLabel}`}
        className="w-full resize-y rounded-b-lg bg-slate-950 p-4 font-mono text-sm leading-6 text-slate-100 placeholder:text-slate-500 focus:outline-none focus:ring-2 focus:ring-inset focus:ring-slate-500 disabled:opacity-60"
      />
    </div>
  );
}
