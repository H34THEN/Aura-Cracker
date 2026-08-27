import { useCallback, useEffect, useState } from "react";
import { format } from "date-fns";
import {
  dailyCoreApi,
  type WeightEntry,
  type WeightTrend,
} from "@/lib/dailyCoreApi";
import { HudPanel } from "@/components/hud/HudPanel";
import { MetricTile } from "@/components/hud/MetricTile";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Alert, AlertDescription } from "@/components/ui/alert";

interface WeightPageProps {
  selectedDate: Date;
}

export function WeightPage({ selectedDate }: WeightPageProps) {
  const dateStr = format(selectedDate, "yyyy-MM-dd");
  const [entries, setEntries] = useState<WeightEntry[]>([]);
  const [latest, setLatest] = useState<WeightEntry | null>(null);
  const [trend, setTrend] = useState<WeightTrend | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [weight, setWeight] = useState("");
  const [unit, setUnit] = useState("kg");

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [e, l, t] = await Promise.all([
        dailyCoreApi.listWeightEntries({ from: dateStr, to: dateStr }),
        dailyCoreApi.getLatestWeight(),
        dailyCoreApi.getWeightTrend(),
      ]);
      setEntries(e);
      setLatest(l);
      setTrend(t);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, [dateStr]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const handleAdd = async () => {
    const w = parseFloat(weight);
    if (isNaN(w)) return;
    try {
      await dailyCoreApi.createWeightEntry({
        measured_at: new Date().toISOString(),
        log_date: dateStr,
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        weight: w,
        unit,
      });
      setWeight("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleDelete = async (entry: WeightEntry) => {
    try {
      await dailyCoreApi.deleteWeightEntry(entry.id, entry.revision);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Weight"
        description={`Log and trend body weight · ${format(selectedDate, "PPP")}`}
      />

      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      <div className="grid gap-4 md:grid-cols-3">
        <HudPanel>
          <MetricTile
            label="Latest"
            value={latest?.weight_kg ?? trend?.latest_kg}
            unit="kg"
            missing={!latest && trend?.latest_kg == null}
          />
        </HudPanel>
        <HudPanel>
          <MetricTile
            label="7-day avg"
            value={trend?.moving_average_7d_kg}
            unit="kg"
            missing={trend?.sample_count === 0}
          />
        </HudPanel>
        <HudPanel>
          <MetricTile label="Samples (7d)" value={trend?.sample_count ?? 0} />
        </HudPanel>
      </div>

      <HudPanel>
        <SectionHeader title="Log Entry" />
        <div className="flex flex-wrap gap-2 max-w-md items-end">
          <div>
            <Label htmlFor="weight">Weight</Label>
            <Input
              id="weight"
              type="number"
              step="0.1"
              value={weight}
              onChange={(e) => setWeight(e.target.value)}
            />
          </div>
          <div>
            <Label htmlFor="unit">Unit</Label>
            <Input id="unit" value={unit} onChange={(e) => setUnit(e.target.value)} className="w-20" />
          </div>
          <Button onClick={handleAdd}>Add</Button>
        </div>
      </HudPanel>

      <HudPanel>
        <SectionHeader title={`Entries · ${dateStr}`} />
        {loading ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Loading…</p>
        ) : entries.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No entries for this day.</p>
        ) : (
          <ul className="space-y-2">
            {entries.map((entry) => (
              <li key={entry.id} className="flex items-center justify-between gap-2 text-sm">
                <span>
                  {entry.weight_kg.toFixed(1)} kg
                  <span className="text-[hsl(var(--text-muted))]">
                    {" "}
                    · {format(new Date(entry.measured_at), "p")}
                  </span>
                </span>
                <Button size="sm" variant="ghost" onClick={() => handleDelete(entry)}>
                  Delete
                </Button>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>
    </div>
  );
}
