import { describe, it, expect, vi, beforeEach } from "vitest";

vi.mock("./config", () => ({
  apiFetch: vi.fn(),
}));

import { apiFetch } from "./config";
import { dailyCoreApi } from "./dailyCoreApi";

const mockFetch = vi.mocked(apiFetch);

function jsonResponse(data: unknown, status = 200): Response {
  return {
    ok: status >= 200 && status < 300,
    status,
    json: () => Promise.resolve(data),
  } as Response;
}

beforeEach(() => {
  mockFetch.mockReset();
});

describe("dailyCoreApi", () => {
  it("getDailySummary calls /api/v1/daily/{date}", async () => {
    const summary = { date: "2026-08-27", profile_id: "p1", habits: [], nutrition: { log_date: "2026-08-27", totals: {}, entry_count: 0 }, workouts: [] };
    mockFetch.mockResolvedValue(jsonResponse(summary));

    const result = await dailyCoreApi.getDailySummary("2026-08-27");

    expect(mockFetch).toHaveBeenCalledWith("/api/v1/daily/2026-08-27", {});
    expect(result.date).toBe("2026-08-27");
  });

  it("listHabits passes status query param", async () => {
    mockFetch.mockResolvedValue(jsonResponse([]));

    await dailyCoreApi.listHabits({ status: "active" });

    expect(mockFetch).toHaveBeenCalledWith("/api/v1/habits?status=active", {});
  });

  it("createHabit POSTs JSON body", async () => {
    const habit = { id: "h1", name: "Meditate", measurement_type: "boolean", schedule_type: "daily", start_date: "2026-08-27", status: "active", schedule_config: {}, timezone: "UTC", profile_id: "p1", created_at: "", updated_at: "", revision: 1 };
    mockFetch.mockResolvedValue(jsonResponse(habit, 201));

    const body = { name: "Meditate", measurement_type: "boolean", schedule_type: "daily", start_date: "2026-08-27" };
    const result = await dailyCoreApi.createHabit(body);

    expect(mockFetch).toHaveBeenCalledWith("/api/v1/habits", expect.objectContaining({ method: "POST" }));
    expect(result.name).toBe("Meditate");
  });

  it("startFast POSTs to /api/v1/fasting/start", async () => {
    mockFetch.mockResolvedValue(jsonResponse({ id: "f1", is_active: true, started_at: "2026-08-27T12:00:00Z", log_date: "2026-08-27", timezone: "UTC", revision: 1, profile_id: "p1", created_at: "", updated_at: "" }, 201));

    await dailyCoreApi.startFast({ preset_label: "16:8" });

    expect(mockFetch).toHaveBeenCalledWith("/api/v1/fasting/start", expect.objectContaining({ method: "POST" }));
  });

  it("getWeightTrend calls /api/v1/weight/trend", async () => {
    mockFetch.mockResolvedValue(jsonResponse({ sample_count: 3, latest_kg: 75, moving_average_7d_kg: 74.5 }));

    const trend = await dailyCoreApi.getWeightTrend();

    expect(mockFetch).toHaveBeenCalledWith("/api/v1/weight/trend", {});
    expect(trend.sample_count).toBe(3);
  });

  it("throws DailyCoreApiError on failure", async () => {
    mockFetch.mockResolvedValue(
      jsonResponse({ code: "CONFLICT", message: "Active fast exists" }, 409)
    );

    await expect(dailyCoreApi.startFast()).rejects.toMatchObject({
      status: 409,
      message: "Active fast exists",
    });
  });
});
