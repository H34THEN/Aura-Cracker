import { useCallback, useEffect, useState } from "react";
import { format } from "date-fns";
import { dailyCoreApi, type DailySummary } from "@/lib/dailyCoreApi";
import { DAILY_CORE_REFRESH_EVENT } from "@/lib/dailyCoreEvents";
import { HudPanel } from "@/components/hud/HudPanel";
import { MetricTile } from "@/components/hud/MetricTile";
import { StatusChip } from "@/components/hud/StatusChip";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { Alert, AlertDescription } from "@/components/ui/alert";

interface DailyTodayPageProps {
  selectedDate: Date;
}

function extractOuraScore(oura: Record<string, unknown> | null | undefined, key: string): number | null {
  if (!oura) return null;
  for (const candidate of [key, `${key}_score`]) {
    const val = oura[candidate];
    if (typeof val === "number") return val;
    if (val && typeof val === "object" && "score" in (val as object)) {
      const s = (val as { score?: unknown }).score;
      if (typeof s === "number") return s;
    }
  }
  return null;
}

function extractOuraSteps(oura: Record<string, unknown> | null | undefined): number | null {
  if (!oura) return null;
  const val = oura.steps;
  return typeof val === "number" ? val : null;
}

export function DailyTodayPage({ selectedDate }: DailyTodayPageProps) {
  const dateStr = format(selectedDate, "yyyy-MM-dd");
  const [summary, setSummary] = useState<DailySummary | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const loadSummary = useCallback(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    dailyCoreApi
      .getDailySummary(dateStr)
      .then((data) => {
        if (!cancelled) setSummary(data);
      })
      .catch((e: Error) => {
        if (!cancelled) setError(e.message);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });
    return () => {
      cancelled = true;
    };
  }, [dateStr]);

  useEffect(() => loadSummary(), [loadSummary]);

  useEffect(() => {
    const onRefresh = () => {
      loadSummary();
    };
    window.addEventListener(DAILY_CORE_REFRESH_EVENT, onRefresh);
    return () => window.removeEventListener(DAILY_CORE_REFRESH_EVENT, onRefresh);
  }, [loadSummary]);

  if (loading) {
    return <p className="text-[hsl(var(--text-muted))]">Loading daily summary…</p>;
  }

  if (error) {
    return (
      <Alert variant="destructive">
        <AlertDescription>{error}</AlertDescription>
      </Alert>
    );
  }

  if (!summary) {
    return (
      <HudPanel>
        <p className="text-[hsl(var(--text-muted))]">No data for {dateStr}.</p>
      </HudPanel>
    );
  }

  const oura = summary.oura;
  const sleepScore = extractOuraScore(oura, "sleep");
  const readinessScore = extractOuraScore(oura, "readiness");
  const activityScore = extractOuraScore(oura, "activity");
  const steps = extractOuraSteps(oura);
  const hasOura = sleepScore != null || readinessScore != null || activityScore != null || steps != null;

  const dueHabits = summary.habits.filter((h) => h.due);
  const completedHabits = dueHabits.filter((h) => h.completed);

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Today"
        description={`Daily overview for ${format(selectedDate, "PPP")}`}
      />

      {/* Oura scores */}
      <HudPanel>
        <SectionHeader title="Oura" description={hasOura ? undefined : "No Oura data synced for this day"} />
        {hasOura ? (
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <MetricTile label="Sleep" value={sleepScore} missing={sleepScore == null} />
            <MetricTile label="Readiness" value={readinessScore} missing={readinessScore == null} />
            <MetricTile label="Activity" value={activityScore} missing={activityScore == null} />
            <MetricTile label="Steps" value={steps} missing={steps == null} />
          </div>
        ) : (
          <p className="text-sm text-[hsl(var(--text-muted))]">Connect Oura sync to see scores here.</p>
        )}
      </HudPanel>

      {/* Habits */}
      <HudPanel>
        <SectionHeader
          title="Habits"
          description={
            dueHabits.length === 0
              ? "No habits due today"
              : `${completedHabits.length} / ${dueHabits.length} completed`
          }
        />
        {dueHabits.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Nothing due — add habits to track daily goals.</p>
        ) : (
          <ul className="space-y-2">
            {dueHabits.map((h) => (
              <li key={h.habit_id} className="flex items-center justify-between gap-2">
                <span className="text-sm">{h.habit_id.slice(0, 8)}…</span>
                <StatusChip variant={h.completed ? "success" : "warning"}>
                  {h.completed ? "Done" : "Pending"}
                </StatusChip>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>

      {/* Nutrition */}
      <HudPanel>
        <SectionHeader
          title="Nutrition"
          description={`${summary.nutrition.entry_count} log${summary.nutrition.entry_count === 1 ? "" : "s"}`}
        />
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
          <MetricTile
            label="Calories"
            value={summary.nutrition.totals.energy_kcal as number | undefined}
            unit="kcal"
            missing={summary.nutrition.entry_count === 0}
          />
          <MetricTile
            label="Protein"
            value={summary.nutrition.totals.protein_g as number | undefined}
            unit="g"
            missing={summary.nutrition.entry_count === 0}
          />
          <MetricTile
            label="Carbs"
            value={summary.nutrition.totals.carbohydrate_g as number | undefined}
            unit="g"
            missing={summary.nutrition.entry_count === 0}
          />
          <MetricTile
            label="Fat"
            value={summary.nutrition.totals.fat_g as number | undefined}
            unit="g"
            missing={summary.nutrition.entry_count === 0}
          />
        </div>
      </HudPanel>

      {/* Fasting */}
      <HudPanel>
        <SectionHeader title="Fasting" />
        {summary.fasting ? (
          <div className="flex items-center gap-3">
            <StatusChip variant={summary.fasting.is_active ? "success" : "muted"}>
              {summary.fasting.is_active ? "Active" : "Completed"}
            </StatusChip>
            {summary.fasting.duration_seconds != null && (
              <span className="text-sm text-[hsl(var(--text-muted))]">
                {Math.floor(summary.fasting.duration_seconds / 3600)}h{" "}
                {Math.floor((summary.fasting.duration_seconds % 3600) / 60)}m
              </span>
            )}
          </div>
        ) : (
          <p className="text-sm text-[hsl(var(--text-muted))]">No fast logged for this day.</p>
        )}
      </HudPanel>

      {/* Weight */}
      <HudPanel>
        <SectionHeader title="Weight" />
        {summary.weight ? (
          <MetricTile label="Latest" value={summary.weight.weight_kg} unit="kg" />
        ) : (
          <p className="text-sm text-[hsl(var(--text-muted))]">No weight entry for this day.</p>
        )}
      </HudPanel>

      {/* Workouts */}
      <HudPanel>
        <SectionHeader title="Workouts" description={`${summary.workouts.length} session(s)`} />
        {summary.workouts.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No workouts logged.</p>
        ) : (
          <ul className="space-y-1">
            {summary.workouts.map((w, i) => (
              <li key={i} className="text-sm">
                {(w as { title?: string }).title ?? "Workout"} —{" "}
                <StatusChip variant="muted">{(w as { status?: string }).status ?? "unknown"}</StatusChip>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>
    </div>
  );
}
