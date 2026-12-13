"use client";
import * as E from "echarts/core";
import {
  LineChart,
  BarChart,
  HeatmapChart,
  ScatterChart,
} from "echarts/charts";
import {
  TooltipComponent,
  GridComponent,
  GeoComponent,
  VisualMapComponent,
} from "echarts/components";
import { SVGRenderer } from "echarts/renderers";
import { useEffect, useRef } from "react";
import { feature } from "topojson-client";
import countries from "world-atlas/countries-110m.json";
E.use([
  SVGRenderer,
  LineChart,
  BarChart,
  HeatmapChart,
  ScatterChart,
  TooltipComponent,
  GridComponent,
  GeoComponent,
  VisualMapComponent,
]);
const world = feature(
  countries as any,
  countries.objects.countries as any,
) as any;
world.features = world.features.filter((f: any) => f.id !== "010");
// Project each antimeridian fragment onto its predominant hemisphere.
for (const f of world.features) {
  const g = f.geometry;
  const shapes = g.type === "Polygon" ? [g.coordinates] : g.coordinates;
  for (const polygon of shapes)
    for (const ring of polygon) {
      const x = ring.map((p: number[]) => p[0]);
      if (Math.max(...x) - Math.min(...x) > 180) {
        const side =
          x.reduce((s: number, n: number) => s + Math.sign(n), 0) < 0 ? -1 : 1;
        for (const p of ring)
          if (Math.abs(p[0]) > 170 && Math.sign(p[0]) !== side)
            p[0] = side * 180;
      }
    }
}
E.registerMap("world", world);
const coords: Record<string, number[]> = {
  US: [-97, 38],
  GB: [-2, 54],
  DE: [10, 51],
  SG: [104, 1],
  JP: [139, 36],
  CA: [-108, 56],
  BR: [-49, -13],
  AU: [135, -25],
  FR: [2, 46],
};
export type Row = Record<string, any>;
export default function Plot({
  rows,
  kind,
  field = "volume",
  height = 245,
}: {
  rows: Row[];
  kind: string;
  field?: string;
  height?: number;
}) {
  const ref = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!ref.current || !rows.length) return;
    const c = E.init(ref.current, undefined, { renderer: "svg" }),
      css = getComputedStyle(ref.current);
    const line = css.getPropertyValue("--border").trim(),
      muted = css.getPropertyValue("--muted").trim(),
      teal = "#25d6b1",
      blue = "#548bff";
    const axis = {
      axisLabel: { color: muted, fontSize: 10, hideOverlap: true },
      axisTick: { show: false },
      axisLine: { show: false },
      splitLine: { lineStyle: { color: line, type: "dashed" } },
    };
    let options: any = {
      grid: { left: 50, right: 15, top: 15, bottom: 29 },
      tooltip: { trigger: "axis" },
      xAxis: {
        ...axis,
        type: "category",
        splitLine: { show: false },
        data: rows.map((r) =>
          r.bucket
            ? new Date(r.bucket).toLocaleString(
                "en-US",
                rows.length > 1 &&
                  Date.parse(rows[1].bucket) - Date.parse(rows[0].bucket) <
                    86400000
                  ? { hour: "numeric" }
                  : { month: "short", day: "numeric" },
              )
            : r.band + "–" + (r.band === 90 ? 100 : r.band + 9),
        ),
      },
      yAxis: {
        ...axis,
        type: "value",
        axisLabel: {
          ...axis.axisLabel,
          formatter: (v: number) => (v >= 1000 ? v / 1000 + "k" : v),
        },
      },
      series: [
        {
          name: field,
          type: kind === "bars" ? "bar" : "line",
          smooth: 0.32,
          symbol: "circle",
          showSymbol: false,
          lineStyle: { width: 3 },
          itemStyle: {
            borderRadius: [5, 5, 0, 0],
            color: kind === "bars" ? blue : teal,
          },
          areaStyle: {
            color: new E.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: "#20debc66" },
              { offset: 1, color: "#20debc00" },
            ]),
          },
          data: rows.map((r) => r[field]),
        },
      ],
    };
    if (kind === "geo")
      options = {
        tooltip: { formatter: (p: any) => p.name + " • " + p.value[2] },
        geo: {
          map: "world",
          silent: true,
          left: 0,
          right: 0,
          top: 6,
          bottom: 6,
          itemStyle: {
            areaColor: css.getPropertyValue("--land").trim(),
            borderColor: line,
          },
        },
        series: [
          {
            type: "scatter",
            coordinateSystem: "geo",
            symbolSize: 11,
            itemStyle: {
              color: teal,
              borderColor: "#25d6b144",
              borderWidth: 7,
            },
            data: rows
              .filter((r) => coords[r.country])
              .map((r) => ({
                name: r.country,
                value: [...coords[r.country], r.total],
              })),
          },
        ],
      };
    if (kind === "heat")
      options = {
        grid: { left: 40, right: 10, top: 10, bottom: 25 },
        tooltip: { formatter: (p: any) => "Risk " + p.value[2] },
        xAxis: {
          ...axis,
          type: "category",
          data: Array.from({ length: 24 }, (_, i) => i),
        },
        yAxis: {
          ...axis,
          type: "category",
          data: ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"],
        },
        visualMap: {
          show: false,
          min: 0,
          max: 60,
          inRange: { color: ["#154569", "#14bfa5", "#ffc76d", "#f17282"] },
        },
        series: [
          {
            type: "heatmap",
            itemStyle: { borderWidth: 3, borderColor: line, borderRadius: 5 },
            data: rows.map((r) => [r.hr, r.dow - 1, r.score]),
          },
        ],
      };
    c.setOption(options);
    const ro = new ResizeObserver(() => c.resize());
    ro.observe(ref.current);
    return () => {
      ro.disconnect();
      c.dispose();
    };
  }, [rows, kind, field]);
  return rows.length ? (
    <div ref={ref} style={{ height, width: "100%" }} />
  ) : (
    <p>No activity in this period</p>
  );
}
