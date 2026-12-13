import { create } from "zustand";
export const useConsole = create<{
  notice: string;
  toast: (msg: string) => void;
}>((set) => ({
  notice: "",
  toast(msg) {
    set({ notice: msg });
    clearTimeout(timer);
    timer = setTimeout(() => set({ notice: "" }), 3600);
  },
}));
let timer: ReturnType<typeof setTimeout>;
export async function api(path: string, body?: unknown, key?: string) {
  const headers: Record<string, string> = {};
  if (body !== undefined) {
    headers["X-CSRF-TOKEN"] = (await (await fetch("/api/token")).json()).token;
    headers["Content-Type"] =
      body instanceof URLSearchParams
        ? "application/x-www-form-urlencoded"
        : "application/json";
    if (key) headers["Idempotency-Key"] = key;
  }
  const res = await fetch("/api/" + path, {
    cache: "no-store",
    method: body === undefined ? "GET" : "POST",
    headers,
    body: body instanceof URLSearchParams ? body : JSON.stringify(body),
  });
  if (res.status === 401 && path !== "login" && path !== "me")
    location.reload();
  const payload = await res.json().catch(() => null);
  if (!res.ok)
    throw Error(
      payload?.detail ||
        (
          {
            401: "Invalid credentials",
            403: "Access denied",
            409: "Conflict. Refresh and retry.",
          } as Record<number, string>
        )[res.status] ||
        "Request failed • " + res.status,
    );
  return payload;
}
