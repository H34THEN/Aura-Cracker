import { useCallback, useEffect, useState } from "react";
import { dailyCoreApi, type FastSession } from "@/lib/dailyCoreApi";
import { HudPanel } from "@/components/hud/HudPanel";
import { MetricTile } from "@/components/hud/MetricTile";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { StatusChip } from "@/components/hud/StatusChip";
import { Button } from "@/components/ui/button";
import { Alert, AlertDescription } from "@/components/ui/alert";

function formatDuration(seconds: number): string {
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = seconds % 60;
  if (h > 0) return `${h}h ${m}m ${s}s`;
  if (m > 0) return `${m}m ${s}s`;
  return `${s}s`;
}

function elapsedSeconds(startedAt: string): number {
  return Math.max(0, Math.floor((Date.now() - new Date(startedAt).getTime()) / 1000));
}

export function FastingPage() {
  const [current, setCurrent] = useState<FastSession | null>(null);
  const [history, setHistory] = useState<FastSession[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [tick, setTick] = useState(0);

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [c, h] = await Promise.all([
        dailyCoreApi.getCurrentFast(),
        dailyCoreApi.getFastingHistory(),
      ]);
      setCurrent(c);
      setHistory(h);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    refresh();
  }, [refresh]);

  useEffect(() => {
    if (!current?.is_active) return;
    const id = setInterval(() => setTick((t) => t + 1), 1000);
    return () => clearInterval(id);
  }, [current?.is_active, current?.started_at]);

  const handleStart = async () => {
    try {
      await dailyCoreApi.startFast({
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        preset_label: "16:8",
        target_duration_seconds: 16 * 3600,
      });
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleEnd = async () => {
    if (!current) return;
    try {
      await dailyCoreApi.endFast({ revision: current.revision });
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const activeElapsed =
    current?.is_active && current.started_at
      ? elapsedSeconds(current.started_at)
      : null;

  return (
    <div className="space-y-6">
      <SectionHeader title="Fasting" description="Track intermittent fasting sessions" />

      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      <HudPanel glow>
        <SectionHeader
          title="Current Fast"
          action={
            current?.is_active ? (
              <Button size="sm" variant="destructive" onClick={handleEnd}>
                End Fast
              </Button>
            ) : (
              <Button size="sm" onClick={handleStart}>
                Start Fast
              </Button>
            )
          }
        />
        {loading ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Loading…</p>
        ) : current?.is_active ? (
          <div className="space-y-3">
            <StatusChip variant="success">Active</StatusChip>
            <MetricTile
              label="Elapsed"
              value={
                activeElapsed != null
                  ? formatDuration(activeElapsed + tick * 0)
                  : "—"
              }
            />
            {current.target_duration_seconds != null && activeElapsed != null && (
              <MetricTile
                label="Target"
                value={formatDuration(current.target_duration_seconds)}
              />
            )}
            {current.preset_label && (
              <p className="text-xs text-[hsl(var(--text-muted))]">Preset: {current.preset_label}</p>
            )}
          </div>
        ) : (
          <p className="text-sm text-[hsl(var(--text-muted))]">No active fast. Start one when ready.</p>
        )}
      </HudPanel>

      <HudPanel>
        <SectionHeader title="History" />
        {history.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No fasting history yet.</p>
        ) : (
          <ul className="space-y-2">
            {history.map((session) => (
              <li
                key={session.id}
                className="flex flex-wrap items-center justify-between gap-2 text-sm border-b border-[hsl(var(--hud-line))] pb-2 last:border-0"
              >
                <span>{session.log_date}</span>
                <div className="flex items-center gap-2">
                  {session.duration_seconds != null && (
                    <span className="text-[hsl(var(--text-muted))]">
                      {formatDuration(session.duration_seconds)}
                    </span>
                  )}
                  <StatusChip variant={session.is_active ? "success" : "muted"}>
                    {session.is_active ? "Active" : "Done"}
                  </StatusChip>
                </div>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>
    </div>
  );
}
