import { cn } from "@/lib/utils";

interface MetricTileProps {
  label: string;
  value: string | number | null | undefined;
  unit?: string;
  missing?: boolean;
  className?: string;
}

export function MetricTile({ label, value, unit, missing, className }: MetricTileProps) {
  const display =
    missing || value === null || value === undefined
      ? "—"
      : typeof value === "number"
        ? value.toLocaleString(undefined, { maximumFractionDigits: 1 })
        : value;

  return (
    <div
      className={cn(
        "rounded-md border border-[hsl(var(--hud-line))] bg-[hsl(var(--surface))] px-3 py-2",
        className
      )}
    >
      <div className="text-xs uppercase tracking-wide text-[hsl(var(--text-muted))]">
        {label}
      </div>
      <div
        className={cn(
          "mt-1 text-xl font-semibold tabular-nums",
          missing ? "text-[hsl(var(--text-muted))]" : "text-[hsl(var(--accent-primary))]"
        )}
      >
        {display}
        {unit && !missing && value != null && (
          <span className="ml-1 text-sm font-normal text-[hsl(var(--text-muted))]">
            {unit}
          </span>
        )}
      </div>
    </div>
  );
}
