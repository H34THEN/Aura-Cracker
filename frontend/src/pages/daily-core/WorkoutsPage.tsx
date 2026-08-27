import { useCallback, useEffect, useState } from "react";
import { format } from "date-fns";
import {
  dailyCoreApi,
  type Exercise,
  type WorkoutSession,
} from "@/lib/dailyCoreApi";
import { HudPanel } from "@/components/hud/HudPanel";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { StatusChip } from "@/components/hud/StatusChip";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Alert, AlertDescription } from "@/components/ui/alert";

interface WorkoutsPageProps {
  selectedDate: Date;
}

export function WorkoutsPage({ selectedDate }: WorkoutsPageProps) {
  const dateStr = format(selectedDate, "yyyy-MM-dd");
  const [exercises, setExercises] = useState<Exercise[]>([]);
  const [sessions, setSessions] = useState<WorkoutSession[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [exerciseName, setExerciseName] = useState("");
  const [sessionTitle, setSessionTitle] = useState("");

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [ex, wo] = await Promise.all([
        dailyCoreApi.listExercises(),
        dailyCoreApi.listWorkouts({ from: dateStr, to: dateStr }),
      ]);
      setExercises(ex);
      setSessions(wo);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, [dateStr]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const handleCreateExercise = async () => {
    if (!exerciseName.trim()) return;
    try {
      await dailyCoreApi.createExercise({
        name: exerciseName.trim(),
        exercise_type: "strength",
      });
      setExerciseName("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleStartSession = async () => {
    try {
      const ex = exercises[0];
      await dailyCoreApi.createWorkout({
        log_date: dateStr,
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        title: sessionTitle.trim() || "Workout",
        session_type: "strength",
        exercises: ex
          ? [
              {
                exercise_id: ex.id,
                exercise_name: ex.name,
                sets: [{ reps: 10, order_index: 0 }],
              },
            ]
          : [],
      });
      setSessionTitle("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleComplete = async (session: WorkoutSession) => {
    try {
      await dailyCoreApi.completeWorkout(session.id, session.revision);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleCancel = async (session: WorkoutSession) => {
    try {
      await dailyCoreApi.cancelWorkout(session.id, session.revision);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Workouts"
        description={`Exercise library and sessions · ${format(selectedDate, "PPP")}`}
      />

      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      <HudPanel>
        <SectionHeader title="Exercise Library" />
        <div className="flex gap-2 mb-4 max-w-md">
          <Input
            placeholder="Exercise name"
            value={exerciseName}
            onChange={(e) => setExerciseName(e.target.value)}
          />
          <Button onClick={handleCreateExercise}>Add</Button>
        </div>
        {exercises.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No exercises yet.</p>
        ) : (
          <ul className="space-y-1">
            {exercises.map((ex) => (
              <li key={ex.id} className="text-sm">
                {ex.name}{" "}
                <span className="text-[hsl(var(--text-muted))]">· {ex.exercise_type}</span>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>

      <HudPanel>
        <SectionHeader
          title="Sessions"
          action={
            <div className="flex gap-2">
              <Input
                placeholder="Session title"
                value={sessionTitle}
                onChange={(e) => setSessionTitle(e.target.value)}
                className="w-40"
              />
              <Button size="sm" onClick={handleStartSession}>
                Log Session
              </Button>
            </div>
          }
        />
        {loading ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Loading…</p>
        ) : sessions.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No sessions for this day.</p>
        ) : (
          <ul className="space-y-3">
            {sessions.map((session) => (
              <li
                key={session.id}
                className="flex flex-wrap items-center justify-between gap-2 border-b border-[hsl(var(--hud-line))] pb-3 last:border-0"
              >
                <div>
                  <div className="font-medium">{session.title ?? "Workout"}</div>
                  <div className="text-xs text-[hsl(var(--text-muted))]">
                    {session.session_type} · {session.exercises.length} exercise(s)
                  </div>
                </div>
                <div className="flex items-center gap-2">
                  <StatusChip
                    variant={
                      session.status === "completed"
                        ? "success"
                        : session.status === "cancelled"
                          ? "muted"
                          : "warning"
                    }
                  >
                    {session.status}
                  </StatusChip>
                  {session.status === "in_progress" && (
                    <>
                      <Button size="sm" variant="outline" onClick={() => handleComplete(session)}>
                        Complete
                      </Button>
                      <Button size="sm" variant="ghost" onClick={() => handleCancel(session)}>
                        Cancel
                      </Button>
                    </>
                  )}
                </div>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>
    </div>
  );
}
