import { useCallback, useEffect, useState } from "react";
import { format } from "date-fns";
import {
  dailyCoreApi,
  type Habit,
  type HabitCreate,
  type HabitDailyStatus,
} from "@/lib/dailyCoreApi";
import { HudPanel } from "@/components/hud/HudPanel";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { StatusChip } from "@/components/hud/StatusChip";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import {
  Select,
  SelectContent,
  SelectItem,
  SelectTrigger,
  SelectValue,
} from "@/components/ui/select";
import { Alert, AlertDescription } from "@/components/ui/alert";

interface HabitsPageProps {
  selectedDate: Date;
}

export function HabitsPage({ selectedDate }: HabitsPageProps) {
  const dateStr = format(selectedDate, "yyyy-MM-dd");
  const [habits, setHabits] = useState<Habit[]>([]);
  const [dailyStatus, setDailyStatus] = useState<HabitDailyStatus[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showForm, setShowForm] = useState(false);
  const [form, setForm] = useState<Partial<HabitCreate>>({
    name: "",
    measurement_type: "boolean",
    schedule_type: "daily",
    start_date: dateStr,
  });

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [h, d] = await Promise.all([
        dailyCoreApi.listHabits({ status: "active" }),
        dailyCoreApi.getHabitsDaily(dateStr),
      ]);
      setHabits(h);
      setDailyStatus(d);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, [dateStr]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const statusFor = (habitId: string) => dailyStatus.find((s) => s.habit_id === habitId);

  const handleCreate = async () => {
    if (!form.name?.trim()) return;
    try {
      await dailyCoreApi.createHabit({
        name: form.name.trim(),
        measurement_type: form.measurement_type ?? "boolean",
        schedule_type: form.schedule_type ?? "daily",
        start_date: form.start_date ?? dateStr,
        target_value: form.target_value,
        unit: form.unit,
      });
      setShowForm(false);
      setForm({ name: "", measurement_type: "boolean", schedule_type: "daily", start_date: dateStr });
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleLog = async (habit: Habit) => {
    try {
      await dailyCoreApi.createHabitEntry(habit.id, {
        log_date: dateStr,
        value: habit.measurement_type === "boolean" ? 1 : undefined,
      });
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleArchive = async (habit: Habit) => {
    try {
      await dailyCoreApi.archiveHabit(habit.id, habit.revision);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Habits"
        description={`Track and log habits for ${format(selectedDate, "PPP")}`}
        action={
          <Button size="sm" onClick={() => setShowForm(!showForm)}>
            {showForm ? "Cancel" : "New Habit"}
          </Button>
        }
      />

      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      {showForm && (
        <HudPanel>
          <div className="grid gap-3 max-w-md">
            <div>
              <Label htmlFor="habit-name">Name</Label>
              <Input
                id="habit-name"
                value={form.name ?? ""}
                onChange={(e) => setForm({ ...form, name: e.target.value })}
              />
            </div>
            <div>
              <Label>Type</Label>
              <Select
                value={form.measurement_type}
                onValueChange={(v) => setForm({ ...form, measurement_type: v })}
              >
                <SelectTrigger>
                  <SelectValue />
                </SelectTrigger>
                <SelectContent>
                  <SelectItem value="boolean">Boolean (done/not)</SelectItem>
                  <SelectItem value="numeric">Numeric</SelectItem>
                </SelectContent>
              </Select>
            </div>
            <Button onClick={handleCreate}>Create</Button>
          </div>
        </HudPanel>
      )}

      <HudPanel>
        <SectionHeader title="Daily Status" />
        {loading ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Loading…</p>
        ) : habits.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">
            No active habits. Create one to get started.
          </p>
        ) : (
          <ul className="space-y-3">
            {habits.map((habit) => {
              const st = statusFor(habit.id);
              return (
                <li
                  key={habit.id}
                  className="flex flex-wrap items-center justify-between gap-2 border-b border-[hsl(var(--hud-line))] pb-3 last:border-0"
                >
                  <div>
                    <div className="font-medium">{habit.name}</div>
                    <div className="text-xs text-[hsl(var(--text-muted))]">
                      {habit.measurement_type} · {habit.schedule_type}
                    </div>
                  </div>
                  <div className="flex items-center gap-2">
                    {st?.due ? (
                      <StatusChip variant={st.completed ? "success" : "warning"}>
                        {st.completed ? "Done" : "Due"}
                      </StatusChip>
                    ) : (
                      <StatusChip variant="muted">Not due</StatusChip>
                    )}
                    {st?.due && !st.completed && (
                      <Button size="sm" variant="outline" onClick={() => handleLog(habit)}>
                        Log
                      </Button>
                    )}
                    <Button size="sm" variant="ghost" onClick={() => handleArchive(habit)}>
                      Archive
                    </Button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </HudPanel>
    </div>
  );
}
