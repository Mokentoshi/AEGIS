"use client";
import { Button } from "./ui/button";
import React, { useEffect, useState, useRef } from "react";
import {
  QueryClient,
  QueryClientProvider,
  useQuery,
  useQueryClient,
} from "@tanstack/react-query";
import {
  LayoutDashboard,
  ArrowRightLeft,
  Wallet,
  ShieldCheck,
  ScanSearch,
  Activity,
  ChartNoAxesCombined,
  ScrollText,
  Server,
  Settings,
  Sun,
  Moon,
  Bell,
  Search,
  Plus,
  Menu,
  X,
  LogOut,
  ArrowUpRight,
  ArrowRight,
  ChevronRight,
  ChevronLeft,
  Clock3,
  Globe2,
  TriangleAlert,
  Landmark,
  Ban,
  Radio,
  Download,
  Check,
  LockKeyhole,
  Command,
  Building2,
  SlidersHorizontal,
} from "lucide-react";
import { motion } from "framer-motion";
import dynamic from "next/dynamic";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { api, useConsole } from "./client";
import type { Row } from "./charts";
const Plot = dynamic(() => import("./charts"), {
  ssr: false,
  loading: () => <div className="skeleton" />,
});
const pages = [
  "Dashboard",
  "Transactions",
  "Accounts",
  "Risk Intelligence",
  "Fraud Investigation",
  "Live Operations",
  "Analytics & Reports",
  "Audit Logs",
  "Infrastructure",
  "Administration",
];
const routes = [
  "",
  "transactions",
  "accounts",
  "risk",
  "fraud",
  "live",
  "analytics",
  "audit",
  "infrastructure",
  "administration",
];
const icons = [
  LayoutDashboard,
  ArrowRightLeft,
  Wallet,
  ShieldCheck,
  ScanSearch,
  Activity,
  ChartNoAxesCombined,
  ScrollText,
  Server,
  Settings,
];
const roles = [
  "ADMINISTRATOR",
  "FINANCIAL_ANALYST",
  "RISK_MANAGER",
  "COMPLIANCE_OFFICER",
  "AUDITOR",
  "OPERATOR",
  "VIEWER",
];
const states = ["COMPLETED", "UNDER_REVIEW", "REJECTED", "REVERSED"];
const countries = ["US", "GB", "DE", "FR", "CA", "AU", "JP", "SG", "BR"];
const money = (n: number, c = "USD", compact = false) =>
  new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: c,
    notation: compact ? "compact" : "standard",
    maximumFractionDigits: 2,
  }).format(n);
const date = (v: string) =>
  new Date(v).toLocaleString("en-GB", {
    month: "short",
    day: "numeric",
    hour: "2-digit",
    minute: "2-digit",
  });
const clean = (v: string) => v.replaceAll("_", " ").toLowerCase();
const short = (v: string) => (v.length > 15 ? v.slice(0, 11) + "…" : v);
function Tag({ value }: { value: string }) {
  return <span className={"tag " + value}>{clean(value)}</span>;
}
function Brand() {
  return (
    <div className="brand">
      <img src="/icon.svg" width="32" alt="" />
      AEGIS
    </div>
  );
}
function Panel({
  title,
  action,
  children,
}: {
  title: string;
  action?: React.ReactNode;
  children: React.ReactNode;
}) {
  return (
    <section>
      <div className="between heading">
        <h3>{title}</h3>
        {action}
      </div>
      {children}
    </section>
  );
}
function Login({ done }: { done: () => void }) {
  const {
    register,
    handleSubmit,
    formState: { isSubmitting },
  } = useForm<{ username: string; password: string }>();
  const [issuer, setIssuer] = useState("");
  useEffect(() => {
    api("token")
      .then((r) => setIssuer(r.issuer))
      .catch(() => setError("Connection failed"));
  }, []);
  const [error, setError] = useState("");
  return (
    <main className="login">
      <form
        onSubmit={handleSubmit(async (v) => {
          try {
            await api("login", new URLSearchParams(v));
            done();
          } catch (e) {
            setError((e as Error).message);
          }
        })}
      >
        <Brand />
        <h1>Welcome back</h1>
        <p>Intelligence. Security. Reliability.</p>
        <label>
          Username
          <input autoComplete="username" required {...register("username")} />
        </label>
        <label>
          Password
          <input
            type="password"
            autoComplete="current-password"
            required
            {...register("password")}
          />
        </label>
        {error && <p className="negative">{error}</p>}
        <button disabled={isSubmitting} className="primary">
          <LockKeyhole /> Sign in <ArrowRight />
        </button>
        {issuer && (
          <a
            href="/api/oauth2/authorization/keycloak"
            className="text-center positive"
          >
            Continue with Keycloak
          </a>
        )}
        <small>Sandbox • Virtual funds only</small>
      </form>
    </main>
  );
}
export default function Console() {
  const [client] = useState(
    () =>
      new QueryClient({
        defaultOptions: {
          queries: { retry: false, refetchOnWindowFocus: false },
        },
      }),
  );
  return (
    <QueryClientProvider client={client}>
      <Session />
    </QueryClientProvider>
  );
}
function Session() {
  const me = useQuery({ queryKey: ["me"], queryFn: () => api("me") });
  if (me.isPending)
    return (
      <main className="login">
        <Brand />
      </main>
    );
  if (me.error)
    return me.error.message === "Invalid credentials" ? (
      <Login done={() => me.refetch()} />
    ) : (
      <main className="login">
        <button onClick={() => me.refetch()}>Connection lost • Retry</button>
      </main>
    );
  return <Workspace me={me.data} />;
}
function Spark({
  rows,
  color,
  field,
}: {
  rows: Row[];
  color: string;
  field: string;
}) {
  const data = rows.slice(-24).map((r) => +r[field]);
  if (data.length < 2) return null;
  const lo = Math.min(...data),
    hi = Math.max(...data);
  const points = data
    .map((n, i) =>
      [
        (100 * i) / (data.length - 1),
        30 - (25 * (n - lo)) / (hi - lo || 1),
      ].join(","),
    )
    .join(" ");
  return (
    <svg className="spark" viewBox="0 0 100 35">
      <defs>
        <linearGradient id={field} x2="0" y2="1">
          <stop stopColor={color} stopOpacity=".33" />
          <stop offset="1" stopColor={color} stopOpacity="0" />
        </linearGradient>
      </defs>
      <polygon
        points={"0,35 " + points + " 100,35"}
        fill={"url(#" + field + ")"}
      />
      <polyline
        points={points}
        fill="none"
        stroke={color}
        strokeLinejoin="round"
        strokeWidth="2"
      />
    </svg>
  );
}
function Workspace({ me }: { me: Row }) {
  const client = useQueryClient(),
    { toast, notice } = useConsole();
  const [issuer, setIssuer] = useState("");
  useEffect(() => {
    api("token")
      .then((t) => setIssuer(t.issuer))
      .catch(() => toast("Identity provider unavailable"));
  }, [toast]);
  const [page, setPage] = useState(0),
    [days, setDays] = useState(30),
    [currency, setCurrency] = useState("USD"),
    [field, setField] = useState("volume");
  const [modal, setModal] = useState(""),
    [selected, setSelected] = useState<Row>({}),
    [q, setQ] = useState(""),
    [search, setSearch] = useState(""),
    [status, setStatus] = useState(""),
    [sort, setSort] = useState("created"),
    [index, setIndex] = useState(0),
    [account, setAccount] = useState("");
  const [light, setLight] = useState(false),
    [mobile, setMobile] = useState(false),
    [busy, setBusy] = useState(false),
    [speed, setSpeed] = useState(0),
    [scenario, setScenario] = useState("Normal"),
    [board, setBoard] = useState(true);
  const key = useRef(""),
    counter = useRef(0);
  const admin = ["SUPER_ADMIN", "ADMINISTRATOR"].includes(me.role),
    write = admin || me.role === "OPERATOR",
    review = admin || ["RISK_MANAGER", "COMPLIANCE_OFFICER"].includes(me.role);
  const visible = (i: number) =>
    i === 9
      ? admin
      : i === 8
        ? admin || me.role === "AUDITOR"
        : i === 7
          ? admin || ["AUDITOR", "COMPLIANCE_OFFICER"].includes(me.role)
          : true;
  function navigate(i: number, acct = "") {
    setPage(i);
    setModal("");
    setMobile(false);
    setQ("");
    setStatus("");
    setIndex(0);
    setAccount(acct);
    window.history.pushState(null, "", "/" + routes[i]);
    window.scrollTo(0, 0);
  }
  function open(name: string, row: Row = {}) {
    setSelected(row);
    setModal(name);
    setSearch("");
    key.current = crypto.randomUUID();
  }
  useEffect(() => {
    function sync() {
      setPage(Math.max(0, routes.indexOf(location.pathname.slice(1))));
      setModal("");
    }
    function shortcut(e: KeyboardEvent) {
      if ((e.ctrlKey || e.metaKey) && e.key === "k") {
        e.preventDefault();
        open("Search");
      }
      if (e.key === "Escape") {
        setModal("");
        setMobile(false);
      }
    }
    sync();
    setLight(localStorage.theme === "light");
    window.addEventListener("keydown", shortcut);
    window.addEventListener("popstate", sync);
    return () => {
      window.removeEventListener("keydown", shortcut);
      window.removeEventListener("popstate", sync);
    };
  }, []);
  function useData(path: string, enabled = true, interval = 0) {
    return useQuery<Row[]>({
      queryKey: [path],
      queryFn: () => api(path),
      enabled,
      refetchInterval: interval || false,
    });
  }
  const params = "days=" + days + "&currency=" + currency;
  const overview = useData(
    "overview?" + params,
    [0, 3, 6].includes(page),
    10000,
  );
  const info = (overview.data || {}) as Row,
    summary = info.summary || {},
    series: Row[] = info.series || [];
  const query = "q=" + encodeURIComponent(q);
  const filters =
    query +
    "&state=" +
    status +
    "&sort=" +
    sort +
    "&account=" +
    encodeURIComponent(account);
  const tx = useData(
    "transactions?" + filters + "&page=" + index,
    page === 1 || page === 3 || page === 5,
    page === 5 ? 2000 : 0,
  );
  const accounts = useData(
    "accounts?" + (modal === "New transfer" ? "" : query),
    page === 2 || modal === "New transfer" || page === 5,
  );
  const cases = useData("incidents", page === 0 || page === 4, 8000);
  const rules = useData("rules", page === 3);
  const alerts = useData("alerts", true, 30000);
  useEffect(() => {
    const source = new EventSource("/api/stream");
    let previous = "";
    source.addEventListener("revision", (e) => {
      if (previous !== e.data)
        client.invalidateQueries({ queryKey: ["alerts"] });
      previous = e.data;
    });
    return () => source.close();
  }, [client]);
  const logs = useData("audit?" + query, page === 7);
  const metrics = useData(
    "metrics",
    page === 8 || (page === 0 && visible(8)),
    5000,
  );
  const orgs = useData(
    "organizations",
    page === 9 && me.role === "SUPER_ADMIN",
  );
  const members = useData("members?" + query, page === 9);
  const details = useData(
    "transactions/" + selected.id,
    modal === "Transaction",
  );
  const detail = (details.data || {}) as Row,
    pay = detail.payment;
  const current = [
    overview,
    tx,
    accounts,
    overview,
    cases,
    alerts,
    overview,
    logs,
    metrics,
    members,
  ][page];
  const refresh = () => client.invalidateQueries();
  async function save(path: string, body: unknown, k?: string) {
    setBusy(true);
    try {
      const r = await api(path, body, k);
      toast(r?.state || "Changes saved");
      setModal("");
      await refresh();
      if (k && r) open("Transaction", r);
    } catch (e) {
      toast((e as Error).message);
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    if (!speed) return;
    let active = true;
    async function tick() {
      const pool = (accounts.data || []).filter(
        (a) => a.currency === "USD" && a.active,
      );
      if (pool.length < 2) {
        toast("Two active USD accounts required");
        setSpeed(0);
        return;
      }
      const i = counter.current++,
        src = pool[i % pool.length],
        dst = pool[(i + 1) % pool.length];
      try {
        await api(
          "transactions",
          {
            src: src.id,
            dst: dst.id,
            country: countries[i % 9],
            amount:
              scenario === "Review"
                ? "22000.00"
                : scenario === "Limit breach"
                  ? "999999.00"
                  : String(10 + ((i * 379) % 2100)),
          },
          crypto.randomUUID(),
        );
      } catch (e) {
        toast((e as Error).message);
        setSpeed(0);
      }
      if (active) timer = setTimeout(tick, 1000 / speed);
    }
    let timer = setTimeout(tick, 200);
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [speed, scenario, accounts.data]);
  async function exportData(pdf = false, period = false) {
    try {
      const result: Row[] = [];
      if (!pdf)
        for (let i = 0; i < 1000; i++) {
          const batch = await api(
            "transactions?" +
              (period ? params : filters) +
              "&size=1000&page=" +
              i,
          );
          result.push(...batch);
          if (batch.length < 1000 || result.length >= batch[0].matches) break;
        }
      if (!result.length && !pdf) {
        toast("No records to export");
        return;
      }
      if (pdf) {
        const { jsPDF } = await import("jspdf");
        const doc = new jsPDF();
        doc
          .setFontSize(18)
          .text("AEGIS   /   " + currency + "   /   " + days + " days", 14, 20);
        doc
          .setFontSize(11)
          .text(
            "Completed volume " +
              money(summary.volume, currency) +
              "     •     " +
              summary.total +
              " transfers",
            14,
            32,
          );
        doc.text(
          "Date                   Volume                  Transfers             Rejected            Risk",
          14,
          48,
        );
        series.forEach((r, i) => {
          if (i && i % 30 === 0) doc.addPage();
          [
            date(r.bucket).slice(0, 6),
            String(r.volume),
            String(r.total),
            String(r.rejected),
            String(r.risk),
          ].forEach((v, j) => doc.text(v, 14 + j * 39, 58 + (i % 30) * 7));
        });
        doc.save("aegis.pdf");
        return;
      }
      const cols = Object.keys(result[0]).filter((k) => k !== "matches");
      const csv = [
        cols.join(","),
        ...result.map((row) =>
          cols
            .map(
              (k) =>
                '"' +
                String(row[k])
                  .replace(/^[=+@-]/, "'$&")
                  .replaceAll('"', '""') +
                '"',
            )
            .join(","),
        ),
      ].join("\r\n");
      const link = document.createElement("a");
      link.href = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
      link.download = "aegis.csv";
      link.click();
      setTimeout(() => URL.revokeObjectURL(link.href), 1000);
    } catch (e) {
      toast((e as Error).message);
    }
  }
  const filter = (
    <input
      placeholder="Search records…"
      value={q}
      onChange={(e) => {
        setQ(e.target.value);
        setIndex(0);
      }}
    />
  );
  const more = (i: number) => (
    <button className="link" onClick={() => navigate(i)}>
      View all <ArrowUpRight />
    </button>
  );
  const select = (values: string[], value: string, fn: (v: string) => void) => (
    <select value={value} onChange={(e) => fn(e.target.value)}>
      {values.map((v) => (
        <option key={v}>{v}</option>
      ))}
    </select>
  );
  const feed = (
    <div className="feed">
      {alerts.data?.slice(0, page === 0 ? 5 : 40).map((r) => (
        <div key={r.seq}>
          <span className="pulse" />
          <div>
            <b>{r.kind}</b>
            <small>
              {short(r.aggregate_id)} · {r.body}
            </small>
          </div>
          <time>{date(r.at)}</time>
        </div>
      ))}
      {!alerts.data?.length && (
        <p>{me.notify ? "Waiting for events" : "Notifications paused"}</p>
      )}
    </div>
  );
  const chart = (
    <Panel
      title="Transaction activity"
      action={select(["volume", "total", "risk", "rejected"], field, setField)}
    >
      <Plot kind="line" field={field} rows={series} />
    </Panel>
  );
  const stats = (
    <div className="stats">
      {Object.entries(metrics.data || {}).map(([k, v]) => (
        <section key={k}>
          <small>{k}</small>
          <h2>{String(v)}</h2>
        </section>
      ))}
    </div>
  );
  const table = (
    cols: string[],
    rows: Row[] = [],
    action?: (r: Row) => void,
  ) => (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            {cols.map((c) => (
              <th key={c}>{c.replaceAll("_", " ")}</th>
            ))}
            {action && <th />}
          </tr>
        </thead>
        <tbody>
          {rows.map((r, i) => (
            <tr
              key={r.id || r.seq || i}
              tabIndex={action ? 0 : undefined}
              onKeyDown={(e) => {
                if (e.key === "Enter") action?.(r);
              }}
              onClick={() => action?.(r)}
            >
              {cols.map((c) => (
                <td key={c}>
                  {["state", "priority", "stage", "role"].includes(c) ? (
                    <Tag value={r[c]} />
                  ) : c === "active" || c === "enabled" ? (
                    <Tag value={r[c] ? "ACTIVE" : "FROZEN"} />
                  ) : [
                      "amount",
                      "balance",
                      "available",
                      "reserved",
                      "ceiling",
                    ].includes(c) ? (
                    money(r[c], r.currency)
                  ) : c === "score" ? (
                    <strong className={r[c] >= 60 ? "negative" : "positive"}>
                      {r[c]}
                    </strong>
                  ) : ["at", "created"].includes(c) ? (
                    date(r[c])
                  ) : c === "id" || c === "aggregate_id" ? (
                    short(r[c])
                  ) : (
                    String(r[c] ?? "—")
                  )}
                </td>
              ))}
              {action && (
                <td>
                  <ChevronRight />
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
      {!rows.length && <p>No records found</p>}
    </div>
  );
  const txList = table(
    ["id", "created", "src", "dst", "amount", "country", "score", "state"],
    tx.data,
    (r) => open("Transaction", r),
  );
  const pagesBar = (
    <div className="actions pager">
      <button disabled={!index} onClick={() => setIndex(index - 1)}>
        <ChevronLeft />
      </button>
      Page {index + 1} · {tx.data?.[0]?.matches ?? 0} records
      <button
        disabled={!(tx.data?.[0]?.matches > (index + 1) * 20)}
        onClick={() => setIndex(index + 1)}
      >
        <ChevronRight />
      </button>
    </div>
  );
  const headline = [
    "Monitor transactions, exposure and account activity.",
    "Search and manage virtual payments.",
    "Balances, reserves and spending controls.",
    "Explainable rules and historical risk patterns.",
    "Review flagged transfers and document decisions.",
    "Follow the Kafka event stream and run scenarios.",
    "Explore trends and generate reports.",
    "Inspect the append-only activity journal.",
    "Live API process and delivery metrics.",
    "Control access to this organization.",
  ];
  return (
    <div className={"shell " + (light ? "light" : "")}>
      {mobile && <div className="shade" onClick={() => setMobile(false)} />}
      <aside className={mobile ? "shown" : ""}>
        <Brand />
        <div className="org">
          <Building2 />
          <div>
            {me.name}
            <small>Sandbox</small>
          </div>
        </div>
        <nav>
          {pages.map((name, i) => {
            const Icon = icons[i];
            return (
              visible(i) && (
                <React.Fragment key={name}>
                  {[0, 3, 6, 8].includes(i) && (
                    <h5>
                      {
                        (
                          {
                            0: "Workspace",
                            3: "Operations",
                            6: "Insights",
                            8: "System",
                          } as Row
                        )[i]
                      }
                    </h5>
                  )}
                  <button
                    className={page === i ? "active" : ""}
                    onClick={() => navigate(i)}
                  >
                    <Icon />
                    {name}
                  </button>
                </React.Fragment>
              )
            );
          })}
        </nav>
        <button className="profile" onClick={() => open("Profile")}>
          <span className="avatar">{me.login.slice(0, 2).toUpperCase()}</span>
          <div>
            {me.login}
            <small>{clean(me.role)}</small>
          </div>
          <Settings />
        </button>
      </aside>
      <div className="workspace">
        <header className="between">
          <div className="actions">
            <button className="mobile" onClick={() => setMobile(true)}>
              <Menu />
            </button>
            <span className="crumb">
              Workspace <ChevronRight />
            </span>
            {pages[page]}
          </div>
          <div className="actions">
            <button className="search" onClick={() => open("Search")}>
              <Search />
              <span>Quick search</span>
              <kbd>Ctrl K</kbd>
            </button>
            <button
              aria-label="Theme"
              onClick={() => {
                localStorage.theme = light ? "dark" : "light";
                setLight(!light);
              }}
            >
              {light ? <Moon /> : <Sun />}
            </button>
            <button
              aria-label="Notifications"
              onClick={() => open("Notifications")}
            >
              <Bell />
            </button>
            <button className="avatar" onClick={() => open("Profile")}>
              {me.login.slice(0, 2).toUpperCase()}
            </button>
          </div>
        </header>
        <motion.main
          key={page}
          initial={{ opacity: 0, y: 5 }}
          animate={{ opacity: 1, y: 0 }}
        >
          <div className="between title">
            <div>
              <h1>{pages[page]}</h1>
              <p>{headline[page]}</p>
            </div>
            <div className="actions">
              {[0, 3, 6].includes(page) && (
                <>
                  {select(["USD", "EUR", "GBP"], currency, setCurrency)}
                  <select
                    value={days}
                    onChange={(e) => setDays(+e.target.value)}
                  >
                    {[1, 7, 30, 90].map((n) => (
                      <option key={n} value={n}>
                        {n === 1 ? "Last 24 hours" : "Last " + n + " days"}
                      </option>
                    ))}
                  </select>
                </>
              )}
              {[0, 1].includes(page) && write && (
                <Button onClick={() => open("New transfer")}>
                  <Plus />
                  New transfer
                </Button>
              )}
              {page === 2 && write && (
                <button className="primary" onClick={() => open("New account")}>
                  <Plus />
                  New account
                </button>
              )}
              {page === 9 && admin && (
                <button className="primary" onClick={() => open("New user")}>
                  <Plus />
                  New user
                </button>
              )}
            </div>
          </div>
          {!visible(page) ? (
            <section>Access denied</section>
          ) : current.isPending ? (
            <div className="skeleton" />
          ) : current.error ? (
            <section>
              {current.error.message}
              <button onClick={() => current.refetch()}>Retry</button>
            </section>
          ) : (
            <>
              {(page === 0 || page === 6) && (
                <div className="stats">
                  {[
                    "Transaction volume",
                    "Active accounts",
                    "Rejection rate",
                    "Average risk score",
                  ].map((name, i) => {
                    const Icon = [ArrowRightLeft, Landmark, Ban, ShieldCheck][
                        i
                      ],
                      color = ["#2ad6b0", "#6298ff", "#fc8a90", "#f6b95e"][i];
                    return (
                      <section key={name}>
                        <div className="actions">
                          <span
                            className="tile"
                            style={{ color, background: color + "1a" }}
                          >
                            <Icon />
                          </span>
                          {name}
                        </div>
                        <h2>
                          {
                            [
                              money(summary.volume || 0, currency, true),
                              info.active,
                              (
                                ((summary.rejected || 0) /
                                  Math.max(1, summary.total)) *
                                100
                              ).toFixed(2) + "%",
                              summary.risk,
                            ][i]
                          }
                          {i === 3 && <small> / 100</small>}
                        </h2>
                        <small>
                          {
                            [
                              summary.total + " payments",
                              currency + " accounts",
                              summary.rejected + " declined",
                              summary.pending + " in review",
                            ][i]
                          }
                        </small>
                        {i !== 1 && (
                          <Spark
                            rows={series}
                            color={color}
                            field={["volume", "total", "rejected", "risk"][i]}
                          />
                        )}
                      </section>
                    );
                  })}
                </div>
              )}
              {page === 0 && (
                <>
                  <div className="grid2">
                    {chart}
                    <Panel title="Global activity" action={<Globe2 />}>
                      <Plot rows={info.geo || []} kind="geo" height={200} />
                      <div className="between countries">
                        {info.geo?.slice(0, 3).map((r: Row) => (
                          <div key={r.country}>
                            <b>{r.country}</b> {r.total}
                          </div>
                        ))}
                      </div>
                    </Panel>
                  </div>
                  <div className="grid2">
                    <Panel title="Recent incidents" action={more(4)}>
                      {table(
                        ["id", "priority", "amount", "score", "stage"],
                        cases.data?.slice(0, 5),
                        (r) => open("Transaction", r),
                      )}
                    </Panel>
                    <Panel title="Live events" action={more(5)}>
                      {feed}
                    </Panel>
                  </div>
                  {visible(8) && (
                    <Panel title="Infrastructure" action={more(8)}>
                      {stats}
                    </Panel>
                  )}
                </>
              )}
              {page === 1 && (
                <section>
                  <div className="actions tools">
                    {filter}
                    <select
                      value={status}
                      onChange={(e) => {
                        setStatus(e.target.value);
                        setIndex(0);
                      }}
                    >
                      <option value="">All statuses</option>
                      {states.map((v) => (
                        <option key={v}>{v}</option>
                      ))}
                    </select>
                    {select(
                      ["created", "oldest", "amount", "risk"],
                      sort,
                      (v) => {
                        setSort(v);
                        setIndex(0);
                      },
                    )}
                    {account && (
                      <button onClick={() => navigate(1)}>
                        {account}
                        <X />
                      </button>
                    )}
                    <button onClick={() => exportData()}>
                      <Download />
                      CSV
                    </button>
                  </div>
                  {txList}
                  {pagesBar}
                </section>
              )}
              {page === 2 && (
                <section>
                  {filter}
                  {table(
                    [
                      "id",
                      "label",
                      "balance",
                      "reserved",
                      "available",
                      "ceiling",
                      "active",
                    ],
                    accounts.data,
                    (r) => open("Account", r),
                  )}
                </section>
              )}
              {page === 3 && (
                <>
                  <div className="grid2">
                    <Panel title="Risk by weekday and hour">
                      <Plot kind="heat" rows={info.heat || []} />
                    </Panel>
                    <Panel title="Score distribution">
                      <Plot
                        kind="bars"
                        field="total"
                        rows={info.distribution || []}
                      />
                    </Panel>
                  </div>
                  <Panel title="Rule weights">
                    <div className="stats">
                      {rules.data?.map((r) => (
                        <form
                          key={r.name}
                          onSubmit={(e) => {
                            e.preventDefault();
                            save("rules", {
                              name: r.name,
                              weight: Number(
                                new FormData(e.currentTarget).get("weight"),
                              ),
                            });
                          }}
                        >
                          <label>
                            {r.name}
                            <div className="actions">
                              <input
                                name="weight"
                                disabled={!admin && me.role !== "RISK_MANAGER"}
                                type="number"
                                min="0"
                                max="100"
                                required
                                defaultValue={r.weight}
                              />
                              {(admin || me.role === "RISK_MANAGER") && (
                                <button aria-label="Save rule">
                                  <Check />
                                </button>
                              )}
                            </div>
                          </label>
                        </form>
                      ))}
                    </div>
                  </Panel>
                  <Panel title="Recent assessments">
                    {txList}
                    {pagesBar}
                  </Panel>
                </>
              )}
              {page === 4 && (
                <Panel
                  title="Case queue"
                  action={
                    <button onClick={() => setBoard(!board)}>
                      {board ? "List view" : "Board view"}
                    </button>
                  }
                >
                  {board ? (
                    <div className="board">
                      {["OPEN", "INVESTIGATING", "CLOSED"].map((stage) => {
                        const rows =
                          cases.data?.filter((r) => r.stage === stage) || [];
                        return (
                          <div key={stage}>
                            <h5>
                              {stage} · {rows.length}
                            </h5>
                            {rows.map((r) => (
                              <button
                                key={r.id}
                                onClick={() => open("Transaction", r)}
                              >
                                <div className="between">
                                  {short(r.id)}
                                  <Tag value={r.priority} />
                                </div>
                                <h3>{money(r.amount, r.currency)}</h3>
                                <small>
                                  {r.src} → {r.dst}
                                </small>
                                <div className="between">
                                  <span>{r.owner || "Unassigned"}</span>
                                  <strong className="negative">
                                    Risk {r.score}
                                  </strong>
                                </div>
                              </button>
                            ))}
                          </div>
                        );
                      })}
                    </div>
                  ) : (
                    table(
                      ["id", "stage", "priority", "owner", "score", "amount"],
                      cases.data,
                      (r) => open("Transaction", r),
                    )
                  )}
                </Panel>
              )}
              {page === 5 && (
                <>
                  {write && (
                    <Panel title="Transaction simulator">
                      <div className="actions">
                        {select(
                          ["Normal", "Review", "Limit breach"],
                          scenario,
                          setScenario,
                        )}
                        {[1, 3, 8].map((n) => (
                          <button
                            key={n}
                            className={speed === n ? "primary" : ""}
                            onClick={() => setSpeed(n)}
                          >
                            {n}/s
                          </button>
                        ))}
                        <button onClick={() => setSpeed(0)} disabled={!speed}>
                          Stop
                        </button>
                        <button
                          onClick={() => {
                            counter.current = 0;
                            setSpeed(speed || 1);
                          }}
                        >
                          Replay
                        </button>
                      </div>
                    </Panel>
                  )}
                  <Panel title="Latest transactions">{txList}</Panel>
                  <Panel title="Kafka deliveries">{feed}</Panel>
                </>
              )}
              {page === 6 && (
                <>
                  {chart}
                  <Panel title="Period comparison">
                    {table(
                      ["period", "volume", "total", "rejected", "risk"],
                      [summary, info.previous]
                        .filter(Boolean)
                        .map((s, i) => ({
                          ...s,
                          period:
                            (i ? "Previous " : "Last ") +
                            days +
                            (days === 1 ? " day" : " days"),
                          volume: money(s.volume, currency),
                        })),
                    )}
                  </Panel>
                  <Panel
                    title="Report builder"
                    action={
                      <div className="actions">
                        <button onClick={() => exportData(false, true)}>
                          Payments CSV
                        </button>
                        <button onClick={() => exportData(true, true)}>
                          Summary PDF
                        </button>
                      </div>
                    }
                  >
                    {table(
                      ["bucket", "volume", "total", "rejected", "risk"],
                      series.map((r) => ({ ...r, bucket: date(r.bucket) })),
                    )}
                  </Panel>
                </>
              )}
              {page === 7 && (
                <Panel
                  title="Audit trail"
                  action={
                    <button
                      onClick={async () => {
                        try {
                          const v = await api("verify");
                          toast(
                            (v.valid ? "Valid" : "Broken") +
                              " chain • " +
                              v.entries +
                              " entries • " +
                              v.discrepancies +
                              " ledger discrepancies",
                          );
                        } catch {
                          toast("Verification failed");
                        }
                      }}
                    >
                      <ShieldCheck />
                      Verify integrity
                    </button>
                  }
                >
                  {filter}
                  {table(
                    ["seq", "at", "actor", "kind", "aggregate_id", "detail"],
                    logs.data,
                    (r) => open("Audit record", r),
                  )}
                </Panel>
              )}
              {page === 8 && (
                <>
                  {stats}
                  <Panel title="Recent deliveries">{feed}</Panel>
                </>
              )}
              {page === 9 && me.role === "SUPER_ADMIN" && (
                <Panel
                  title="Organizations"
                  action={
                    <button onClick={() => open("New organization")}>
                      <Plus />
                      New organization
                    </button>
                  }
                >
                  {table(["id", "name"], orgs.data)}
                </Panel>
              )}
              {page === 9 && (
                <section>
                  {filter}
                  {table(["login", "role", "enabled"], members.data, (r) =>
                    r.role === "SUPER_ADMIN" || r.login === me.login
                      ? open("Profile")
                      : open("Edit user", r),
                  )}
                </section>
              )}
            </>
          )}
        </motion.main>
      </div>
      {modal && (
        <div
          className="shade"
          onMouseDown={(e) => {
            if (e.currentTarget === e.target) setModal("");
          }}
        >
          <article role="dialog" aria-label={modal}>
            <div className="between heading">
              <h2>{modal}</h2>
              <button aria-label="Close" onClick={() => setModal("")}>
                <X />
              </button>
            </div>
            {modal === "Search" && (
              <>
                <input
                  autoFocus
                  placeholder="Find page or transaction…"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                />
                {pages.map(
                  (v, i) =>
                    visible(i) &&
                    v.toLowerCase().includes(search.toLowerCase()) && (
                      <button
                        className="option"
                        key={v}
                        onClick={() => navigate(i)}
                      >
                        {v}
                        <ChevronRight />
                      </button>
                    ),
                )}
                {search && (
                  <button
                    className="option"
                    onClick={() => {
                      navigate(1);
                      setQ(search);
                    }}
                  >
                    Search payments for “{search}”
                  </button>
                )}
              </>
            )}
            {modal === "Profile" && (
              <>
                <h3>
                  {me.login} · {clean(me.role)}
                </h3>
                <p>{me.name}</p>
                {issuer && (
                  <a
                    className="option positive"
                    target="_blank"
                    rel="noreferrer"
                    href={issuer + "/account/"}
                  >
                    Keycloak • MFA and sessions
                  </a>
                )}
                <button
                  onClick={() => save("preferences?notify=" + !me.notify, {})}
                >
                  {me.notify ? "Pause" : "Enable"} notifications
                </button>
                <button
                  className="option"
                  onClick={async () => {
                    setSpeed(0);
                    await api("logout", {});
                    client.clear();
                    location.assign("/");
                  }}
                >
                  <LogOut />
                  Sign out
                </button>
              </>
            )}
            {modal === "Notifications" && feed}
            {modal === "New organization" && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  save(
                    "organizations",
                    Object.fromEntries(new FormData(e.currentTarget)),
                  );
                }}
              >
                <label>
                  Organization name
                  <input required name="name" maxLength={60} />
                </label>
                <label>
                  Administrator login
                  <input
                    name="login"
                    required
                    pattern={"[a-zA-Z0-9_\\-]{3,48}"}
                  />
                </label>
                <label>
                  Administrator password
                  <input
                    type="password"
                    name="password"
                    required
                    minLength={12}
                    maxLength={60}
                  />
                </label>
                <button disabled={busy} className="primary">
                  Create organization
                </button>
              </form>
            )}
            {modal === "Audit record" &&
              Object.entries(selected).map(([k, v]) => (
                <p key={k}>
                  {k} <b>{String(v)}</b>
                </p>
              ))}
            {[
              "New transfer",
              "New account",
              "Account",
              "New user",
              "Edit user",
            ].includes(modal) && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  const f = Object.fromEntries(
                    new FormData(e.currentTarget),
                  ) as Record<string, string>;
                  if (modal === "New transfer") {
                    if (
                      !z
                        .string()
                        .regex(/^\d{1,15}(\.\d{1,2})?$/)
                        .safeParse(f.amount).success ||
                      Number(f.amount) <= 0 ||
                      f.src === f.dst
                    ) {
                      toast("Choose distinct accounts and a positive amount");
                      return;
                    }
                    save("transactions", f, key.current);
                  } else if (modal === "New account") save("accounts", f);
                  else if (modal === "Account")
                    save("accounts/" + selected.id, {
                      ...f,
                      active: f.active === "on",
                      version: selected.version,
                    });
                  else
                    save("members", {
                      ...f,
                      enabled: f.enabled === "on",
                      password: f.password || null,
                    });
                }}
              >
                {modal === "New transfer" ? (
                  <>
                    {["src", "dst"].map((k, i) => (
                      <label key={k}>
                        {i ? "To" : "From"}
                        <select name={k} required defaultValue="">
                          <option disabled value="">
                            Select account
                          </option>
                          {accounts.data
                            ?.filter((r) => r.active)
                            .map((r) => (
                              <option key={r.id} value={r.id}>
                                {r.id} · {r.label} · {r.currency}
                              </option>
                            ))}
                        </select>
                      </label>
                    ))}
                    <label>
                      Amount
                      <input
                        name="amount"
                        required
                        inputMode="decimal"
                        placeholder="0.00"
                      />
                    </label>
                    <label>
                      Origin
                      <select name="country">
                        {countries.map((c) => (
                          <option key={c}>{c}</option>
                        ))}
                      </select>
                    </label>
                  </>
                ) : modal === "Account" ? (
                  <>
                    <h3>
                      {selected.id} · {selected.label}
                    </h3>
                    <p>
                      Available {money(selected.available, selected.currency)} ·
                      Reserved {money(selected.reserved, selected.currency)}
                    </p>
                    <button
                      type="button"
                      onClick={() => navigate(1, selected.id)}
                    >
                      Account statement <ArrowUpRight />
                    </button>
                    <label>
                      Transfer limit
                      <input
                        disabled={!write}
                        name="ceiling"
                        defaultValue={selected.ceiling}
                        required
                      />
                    </label>
                    <label>
                      <input
                        disabled={!write}
                        type="checkbox"
                        name="active"
                        defaultChecked={selected.active}
                      />{" "}
                      Active
                    </label>
                  </>
                ) : modal === "New account" ? (
                  <>
                    <label>
                      Account label
                      <input name="label" required maxLength={60} />
                    </label>
                    <label>
                      Currency
                      <select name="currency">
                        <option>USD</option>
                        <option>EUR</option>
                        <option>GBP</option>
                      </select>
                    </label>
                  </>
                ) : (
                  <>
                    <label>
                      Login
                      <input
                        readOnly={!!selected.login}
                        name="login"
                        defaultValue={selected.login}
                        required
                      />
                    </label>
                    <label>
                      Role
                      <select
                        name="role"
                        defaultValue={selected.role || "VIEWER"}
                      >
                        {roles.map((r) => (
                          <option key={r}>{r}</option>
                        ))}
                      </select>
                    </label>
                    <label>
                      New password
                      <input
                        name="password"
                        type="password"
                        minLength={12}
                        required={!selected.login}
                      />
                    </label>
                    <label>
                      <input
                        type="checkbox"
                        name="enabled"
                        defaultChecked={selected.enabled ?? true}
                      />{" "}
                      Enabled
                    </label>
                  </>
                )}
                {(modal !== "Account" || write) && (
                  <button disabled={busy} className="primary">
                    {modal === "New transfer"
                      ? "Submit transfer"
                      : "Save changes"}
                  </button>
                )}
              </form>
            )}
            {modal === "Transaction" &&
              (pay ? (
                <>
                  <small>{pay.id}</small>
                  <div className="between">
                    <h2>{money(pay.amount, pay.currency)}</h2>
                    <Tag value={pay.state} />
                  </div>
                  <div className="pair">
                    <button onClick={() => navigate(1, pay.src)}>
                      {pay.src}
                    </button>
                    <ArrowRight />
                    <button onClick={() => navigate(1, pay.dst)}>
                      {pay.dst}
                    </button>
                  </div>
                  <h3>Risk score · {pay.score}/100</h3>
                  <p>{pay.reasons || "No rules triggered"}</p>
                  {review &&
                    ["UNDER_REVIEW", "COMPLETED"].includes(pay.state) && (
                      <form
                        onSubmit={(e) => {
                          e.preventDefault();
                          const action = (
                            e.nativeEvent as SubmitEvent
                          ).submitter?.getAttribute("value");
                          save("transactions/" + pay.id + "/" + action, {
                            note: new FormData(e.currentTarget).get("note"),
                          });
                        }}
                      >
                        <input
                          name="note"
                          maxLength={400}
                          placeholder="Decision note"
                        />
                        <div className="actions">
                          {(pay.state === "COMPLETED"
                            ? ["reverse"]
                            : ["claim", "comment", "reject", "approve"]
                          ).map((a) => (
                            <button disabled={busy} key={a} value={a}>
                              {a}
                            </button>
                          ))}
                        </div>
                      </form>
                    )}
                  <h3>Journal</h3>
                  {table(
                    ["debit", "credit", "amount", "posted"],
                    detail.journal,
                  )}
                  <h3>Timeline</h3>
                  {detail.events.map((r: Row) => (
                    <div className="event" key={r.seq}>
                      <time>{date(r.at)}</time>
                      <div>
                        <b>{r.kind}</b>
                        <small>
                          {r.actor} · {r.detail}
                        </small>
                      </div>
                    </div>
                  ))}
                </>
              ) : details.error ? (
                <p>Could not load transaction</p>
              ) : (
                <div className="skeleton" />
              ))}
          </article>
        </div>
      )}
      {notice && <div role="status">{notice}</div>}
    </div>
  );
}
