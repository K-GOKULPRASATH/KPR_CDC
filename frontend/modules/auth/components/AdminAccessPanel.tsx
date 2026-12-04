"use client";

import { useCallback, useEffect, useMemo, useState } from "react";
import { authService } from "@/modules/auth/services/authService";
import {
  ApiError,
  type Role,
  type UserResponse,
} from "@/modules/auth/types/auth.types";
import { DESIGNATION_LABELS } from "@/modules/auth/utils/kprietEmailPolicy";
import { SpinnerIcon } from "@/modules/auth/components/AuthFormPrimitives";

interface AdminAccessPanelProps {
  currentUserId: string;
}

export function AdminAccessPanel({ currentUserId }: AdminAccessPanelProps) {
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [updatingId, setUpdatingId] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [roleFilter, setRoleFilter] = useState<Role | "ALL">("ALL");
  const [statusFilter, setStatusFilter] = useState<"ALL" | "ACTIVE" | "REVOKED">(
    "ALL"
  );
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [noticeMessage, setNoticeMessage] = useState<string | null>(null);

  const fetchUsers = useCallback(async () => {
    try {
      const list = await authService.listAdminUsers();
      setUsers(list);
      setErrorMessage(null);
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to load institutional user accounts."
      );
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    let cancelled = false;
    authService
      .listAdminUsers()
      .then((list) => {
        if (!cancelled) {
          setUsers(list);
          setErrorMessage(null);
        }
      })
      .catch((error: unknown) => {
        if (!cancelled) {
          setErrorMessage(
            error instanceof ApiError
              ? error.detail
              : "Unable to load institutional user accounts."
          );
        }
      })
      .finally(() => {
        if (!cancelled) {
          setIsLoading(false);
        }
      });
    return () => {
      cancelled = true;
    };
  }, []);

  function handleRefresh() {
    setIsLoading(true);
    setErrorMessage(null);
    void fetchUsers();
  }

  const filteredUsers = useMemo(() => {
    const query = search.trim().toLowerCase();
    return users.filter((item) => {
      if (roleFilter !== "ALL" && item.role !== roleFilter) return false;
      if (statusFilter === "ACTIVE" && !item.active) return false;
      if (statusFilter === "REVOKED" && item.active) return false;
      if (
        query &&
        !item.email.toLowerCase().includes(query) &&
        !item.name.toLowerCase().includes(query) &&
        !item.department.toLowerCase().includes(query)
      ) {
        return false;
      }
      return true;
    });
  }, [roleFilter, search, statusFilter, users]);

  async function handleToggleAccess(target: UserResponse) {
    if (updatingId) return;
    setUpdatingId(target.id);
    setErrorMessage(null);
    setNoticeMessage(null);

    try {
      const updated = await authService.updateUserAccess(target.id, {
        active: !target.active,
      });
      setUsers((prev) =>
        prev.map((item) => (item.id === updated.id ? updated : item))
      );
      setNoticeMessage(
        updated.active
          ? `Granted login access to ${updated.email}.`
          : `Revoked login access and active sessions for ${updated.email}.`
      );
    } catch (error) {
      setErrorMessage(
        error instanceof ApiError
          ? error.detail
          : "Unable to update user access."
      );
    } finally {
      setUpdatingId(null);
    }
  }

  return (
    <section
      aria-labelledby="admin-access-heading"
      className="rounded-xl border border-brand-navy-20 bg-brand-white p-6 shadow-xs"
    >
      <div className="flex flex-col justify-between gap-3 sm:flex-row sm:items-center">
        <div>
          <h2
            id="admin-access-heading"
            className="font-display text-lg font-bold text-brand-navy"
          >
            Access Governance (Grant / Revoke Login)
          </h2>
          <p className="mt-1 text-sm text-brand-slate">
            Manage @kpriet.ac.in accounts. Revoking access immediately blocks
            login and invalidates active refresh sessions.
          </p>
        </div>
        <button
          type="button"
          onClick={handleRefresh}
          disabled={isLoading}
          className="inline-flex items-center gap-2 self-start rounded-md border border-brand-navy-20 bg-brand-white px-3 py-1.5 text-sm font-medium text-brand-navy hover:bg-brand-mist focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-brand-deep-teal disabled:opacity-60"
        >
          {isLoading ? <SpinnerIcon /> : null}
          <span>Refresh list</span>
        </button>
      </div>

      {errorMessage && (
        <div
          role="alert"
          className="mt-4 rounded-md border border-brand-maroon/40 bg-brand-maroon-15 px-3 py-2 text-sm font-medium text-brand-navy"
        >
          {errorMessage}
        </div>
      )}

      {noticeMessage && (
        <div
          role="status"
          className="mt-4 rounded-md border border-brand-mint bg-brand-mint-30 px-3 py-2 text-sm font-medium text-brand-navy"
        >
          {noticeMessage}
        </div>
      )}

      <div className="mt-4 grid gap-3 sm:grid-cols-3">
        <input
          type="search"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          placeholder="Search by email, name, or department..."
          aria-label="Search accounts"
          className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy placeholder:text-brand-slate focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
        />
        <select
          value={roleFilter}
          onChange={(e) => setRoleFilter(e.target.value as Role | "ALL")}
          aria-label="Filter by role"
          className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
        >
          <option value="ALL">All roles</option>
          <option value="STUDENT">Student</option>
          <option value="STAFF">Staff / Dept Office</option>
          <option value="ADMIN">Admin</option>
        </select>
        <select
          value={statusFilter}
          onChange={(e) =>
            setStatusFilter(e.target.value as "ALL" | "ACTIVE" | "REVOKED")
          }
          aria-label="Filter by access status"
          className="rounded-md border border-brand-navy-20 bg-brand-white px-3 py-2 text-sm text-brand-navy focus:border-brand-deep-teal focus:outline-none focus:ring-2 focus:ring-brand-deep-teal/20"
        >
          <option value="ALL">All statuses</option>
          <option value="ACTIVE">Access Granted</option>
          <option value="REVOKED">Access Revoked</option>
        </select>
      </div>

      <div className="mt-4 overflow-x-auto">
        {isLoading ? (
          <div className="flex items-center gap-2 py-6 text-sm text-brand-slate">
            <SpinnerIcon />
            <span>Loading accounts...</span>
          </div>
        ) : filteredUsers.length === 0 ? (
          <p className="py-6 text-sm text-brand-slate">
            No matching institutional accounts found.
          </p>
        ) : (
          <table className="min-w-full divide-y divide-brand-navy-20 text-left text-sm">
            <thead>
              <tr className="text-[11px] font-bold uppercase tracking-[0.15em] text-brand-slate">
                <th className="py-2.5 pr-4">User</th>
                <th className="py-2.5 pr-4">Designation &amp; Scope</th>
                <th className="py-2.5 pr-4">Status</th>
                <th className="py-2.5 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-brand-navy-10">
              {filteredUsers.map((item) => {
                const isSelf = item.id === currentUserId;
                const isPrimaryAdmin =
                  item.email.toLowerCase() === "admin@kpriet.ac.in";
                const locked = isSelf || isPrimaryAdmin;
                const busy = updatingId === item.id;

                return (
                  <tr key={item.id}>
                    <td className="py-3 pr-4">
                      <div className="font-medium text-brand-navy">
                        {item.name}
                      </div>
                      <div className="font-mono text-xs text-brand-slate">
                        {item.email}
                      </div>
                    </td>
                    <td className="py-3 pr-4">
                      <div className="font-medium text-brand-navy">
                        {DESIGNATION_LABELS[item.designation] ??
                          item.designation}
                      </div>
                      <div className="text-xs text-brand-slate">
                        {item.role} · {item.department}
                        {item.passingYear ? ` · Batch ${item.passingYear}` : ""}
                      </div>
                    </td>
                    <td className="py-3 pr-4">
                      <span
                        className={
                          item.active
                            ? "inline-flex items-center rounded-full border border-brand-mint bg-brand-mint-30 px-2.5 py-0.5 text-xs font-medium text-brand-navy"
                            : "inline-flex items-center rounded-full border border-brand-maroon/40 bg-brand-maroon-15 px-2.5 py-0.5 text-xs font-medium text-brand-navy"
                        }
                      >
                        {item.active ? "Granted" : "Revoked"}
                      </span>
                    </td>
                    <td className="py-3 text-right">
                      {locked ? (
                        <span className="text-xs text-brand-slate">
                          Protected admin
                        </span>
                      ) : (
                        <button
                          type="button"
                          disabled={Boolean(updatingId)}
                          onClick={() => void handleToggleAccess(item)}
                          className={
                            item.active
                              ? "rounded-md border border-brand-maroon bg-brand-white px-2.5 py-1 text-xs font-medium text-brand-maroon hover:bg-brand-maroon-15 disabled:opacity-50"
                              : "rounded-md bg-brand-deep-teal px-2.5 py-1 text-xs font-medium text-brand-white hover:bg-brand-navy disabled:opacity-50"
                          }
                        >
                          {busy
                            ? "Updating..."
                            : item.active
                              ? "Revoke Access"
                              : "Grant Access"}
                        </button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>
    </section>
  );
}
