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
    <div className="flex flex-col rounded-lg border border-brand-navy-20 bg-brand-white">
      <div className="flex flex-wrap items-center justify-between gap-2 border-b border-brand-navy-20 bg-brand-mist px-3 py-2 text-xs text-brand-navy">
        <div className="flex items-center gap-2">
          <label htmlFor={id} className="font-semibold text-brand-navy">
            Source Editor ({languageLabel})
          </label>
          <span className="text-brand-slate">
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
            className="rounded border border-brand-navy-20 bg-brand-white px-2 py-1 font-medium text-brand-navy hover:bg-brand-mist focus:outline-none focus:ring-2 focus:ring-brand-deep-teal"
          >
            {captureTab ? "Tab: Indent" : "Tab: Navigate"}
          </button>
          {onReset ? (
            <button
              type="button"
              onClick={onReset}
              disabled={disabled}
              className="rounded border border-brand-navy-20 bg-brand-white px-2 py-1 font-medium text-brand-navy hover:bg-brand-mist disabled:opacity-50 focus:outline-none focus:ring-2 focus:ring-brand-deep-teal"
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
        className="w-full resize-y rounded-b-lg bg-brand-navy p-4 font-mono text-sm leading-6 text-brand-white placeholder:text-brand-navy-40 focus:outline-none focus:ring-2 focus:ring-inset focus:ring-brand-deep-teal disabled:opacity-60"
      />
    </div>
  );
}
