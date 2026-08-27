/**
 * Typed client for Daily Core `/api/v1` routes.
 */

import { apiFetch } from "./config";

const V1 = "/api/v1";

// --- Shared ---

export interface SyncMeta {
  id: string;
  profile_id: string;
  created_at: string;
  updated_at: string;
  revision: number;
}

export interface ApiError {
  code: string;
  message: string;
  details?: Record<string, unknown>;
}

export class DailyCoreApiError extends Error {
  status: number;
  body: ApiError;

  constructor(status: number, body: ApiError) {
    super(body.message);
    this.name = "DailyCoreApiError";
    this.status = status;
    this.body = body;
  }
}

async function readJson<T>(res: Response): Promise<T> {
  const data = await res.json();
  if (!res.ok) {
    throw new DailyCoreApiError(res.status, data as ApiError);
  }
  return data as T;
}

async function readJsonOrNull<T>(res: Response): Promise<T | null> {
  if (res.status === 204) return null;
  return readJson<T>(res);
}

async function v1Fetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const res = await apiFetch(path, init);
  return readJson<T>(res);
}

async function v1FetchOrNull<T>(path: string, init: RequestInit = {}): Promise<T | null> {
  const res = await apiFetch(path, init);
  return readJsonOrNull<T>(res);
}

function jsonBody(body: unknown): RequestInit {
  return {
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  };
}

function qs(params: Record<string, string | number | undefined | null>): string {
  const search = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== "") {
      search.set(key, String(value));
    }
  }
  const s = search.toString();
  return s ? `?${s}` : "";
}

// --- Profile ---

export interface Profile extends SyncMeta {
  display_name: string;
  is_primary: boolean;
}

// --- Habits ---

export interface HabitCreate {
  id?: string;
  name: string;
  description?: string | null;
  measurement_type: string;
  target_value?: number | null;
  unit?: string | null;
  status?: string;
  start_date: string;
  end_date?: string | null;
  schedule_type: string;
  schedule_config?: Record<string, unknown>;
  timezone?: string;
}

export interface HabitUpdate {
  revision: number;
  name?: string;
  description?: string | null;
  target_value?: number | null;
  unit?: string | null;
  status?: string;
  end_date?: string | null;
  schedule_type?: string;
  schedule_config?: Record<string, unknown>;
  timezone?: string;
}

export interface Habit extends SyncMeta {
  name: string;
  description?: string | null;
  measurement_type: string;
  target_value?: number | null;
  unit?: string | null;
  status: string;
  start_date: string;
  end_date?: string | null;
  schedule_type: string;
  schedule_config: Record<string, unknown>;
  timezone: string;
}

export interface HabitEntryCreate {
  id?: string;
  log_date: string;
  event_at?: string | null;
  value?: number | null;
  notes?: string | null;
  timezone?: string;
}

export interface HabitEntryUpdate {
  revision: number;
  value?: number | null;
  notes?: string | null;
  event_at?: string | null;
}

export interface HabitEntry extends SyncMeta {
  habit_id: string;
  log_date: string;
  event_at?: string | null;
  value?: number | null;
  notes?: string | null;
  timezone: string;
}

export interface HabitDailyStatus {
  habit_id: string;
  due: boolean;
  completed: boolean;
  total_value: number;
  target_value?: number | null;
  measurement_type: string;
  entry_count: number;
  weekly_target?: number | null;
  weekly_count?: number | null;
}

// --- Nutrition ---

export interface NutrientExtra {
  amount?: number | null;
  unit?: string | null;
}

export interface FoodCreate {
  id?: string;
  name: string;
  brand?: string | null;
  barcode?: string | null;
  provider_name?: string | null;
  provider_record_id?: string | null;
  source?: string;
  energy_kcal?: number | null;
  protein_g?: number | null;
  carbohydrate_g?: number | null;
  fat_g?: number | null;
  fiber_g?: number | null;
  sugar_g?: number | null;
  sodium_mg?: number | null;
  extra_nutrients?: Record<string, NutrientExtra | Record<string, unknown>> | null;
}

export interface FoodUpdate {
  revision: number;
  name?: string;
  brand?: string | null;
  energy_kcal?: number | null;
  protein_g?: number | null;
  carbohydrate_g?: number | null;
  fat_g?: number | null;
  fiber_g?: number | null;
  sugar_g?: number | null;
  sodium_mg?: number | null;
  extra_nutrients?: Record<string, unknown> | null;
}

export interface FoodServing {
  id: string;
  food_id: string;
  label: string;
  amount: number;
  unit: string;
  grams_equivalent?: number | null;
}

export interface FoodServingCreate {
  id?: string;
  label: string;
  amount: number;
  unit: string;
  grams_equivalent?: number | null;
}

export interface Food extends SyncMeta {
  name: string;
  brand?: string | null;
  barcode?: string | null;
  provider_name?: string | null;
  provider_record_id?: string | null;
  source: string;
  energy_kcal?: number | null;
  protein_g?: number | null;
  carbohydrate_g?: number | null;
  fat_g?: number | null;
  fiber_g?: number | null;
  sugar_g?: number | null;
  sodium_mg?: number | null;
  extra_nutrients?: Record<string, unknown> | null;
  servings: FoodServing[];
}

export interface FoodDiaryEntryCreate {
  id?: string;
  logged_at: string;
  log_date: string;
  timezone: string;
  meal_category?: string | null;
  serving_amount?: number;
  serving_unit?: string;
  food_id?: string | null;
  food_name_snapshot?: string | null;
  nutrient_snapshot?: Record<string, unknown> | null;
  notes?: string | null;
}

export interface FoodDiaryEntryUpdate {
  revision: number;
  serving_amount?: number;
  meal_category?: string | null;
  notes?: string | null;
}

export interface FoodDiaryEntry extends SyncMeta {
  logged_at: string;
  log_date: string;
  timezone: string;
  meal_category?: string | null;
  serving_amount: number;
  serving_unit: string;
  food_id?: string | null;
  food_name_snapshot: string;
  nutrient_snapshot: Record<string, unknown>;
  notes?: string | null;
}

export interface RecipeIngredientCreate {
  id?: string;
  food_id?: string | null;
  food_name: string;
  serving_amount: number;
  serving_unit: string;
  nutrient_snapshot?: Record<string, unknown> | null;
  order_index?: number;
}

export interface RecipeCreate {
  id?: string;
  name: string;
  servings_yield?: number;
  notes?: string | null;
  ingredients?: RecipeIngredientCreate[];
}

export interface Recipe extends SyncMeta {
  name: string;
  servings_yield: number;
  notes?: string | null;
  ingredients: Record<string, unknown>[];
  nutrient_totals: Record<string, unknown>;
  per_serving: Record<string, unknown>;
}

export interface SavedMealItemCreate {
  id?: string;
  food_id?: string | null;
  food_name: string;
  serving_amount: number;
  serving_unit: string;
  nutrient_snapshot?: Record<string, unknown> | null;
  order_index?: number;
}

export interface SavedMealCreate {
  id?: string;
  name: string;
  notes?: string | null;
  items?: SavedMealItemCreate[];
}

export interface SavedMeal extends SyncMeta {
  name: string;
  notes?: string | null;
  items: Record<string, unknown>[];
  nutrient_totals: Record<string, unknown>;
}

export interface NutritionDailyTotals {
  log_date: string;
  totals: Record<string, number | null | undefined>;
  entry_count: number;
}

// --- Fasting ---

export interface FastStart {
  id?: string;
  started_at?: string | null;
  target_duration_seconds?: number | null;
  preset_label?: string | null;
  timezone?: string;
  notes?: string | null;
}

export interface FastEnd {
  revision: number;
  ended_at?: string | null;
  notes?: string | null;
}

export interface FastUpdate {
  revision: number;
  started_at?: string | null;
  ended_at?: string | null;
  notes?: string | null;
}

export interface FastSession extends SyncMeta {
  started_at: string;
  ended_at?: string | null;
  target_duration_seconds?: number | null;
  preset_label?: string | null;
  log_date: string;
  timezone: string;
  notes?: string | null;
  duration_seconds?: number | null;
  is_active: boolean;
}

// --- Weight ---

export interface WeightEntryCreate {
  id?: string;
  measured_at: string;
  log_date?: string | null;
  timezone?: string;
  weight: number;
  unit?: string;
  source?: string;
  notes?: string | null;
}

export interface WeightEntryUpdate {
  revision: number;
  weight?: number;
  unit?: string;
  measured_at?: string;
  notes?: string | null;
}

export interface WeightEntry extends SyncMeta {
  measured_at: string;
  log_date: string;
  timezone: string;
  weight_kg: number;
  input_unit?: string | null;
  source: string;
  notes?: string | null;
}

export interface WeightTrend {
  latest_kg?: number | null;
  moving_average_7d_kg?: number | null;
  sample_count: number;
}

// --- Workouts ---

export interface ExerciseVideoCreate {
  id?: string;
  url: string;
  provider_type?: string;
  title?: string | null;
  creator?: string | null;
  start_offset_seconds?: number | null;
  notes?: string | null;
}

export interface ExerciseCreate {
  id?: string;
  name: string;
  exercise_type: string;
  movement_pattern?: string | null;
  equipment?: string | null;
  muscle_groups?: string[] | null;
  instructions?: string | null;
  is_bodyweight?: boolean;
  status?: string;
  videos?: ExerciseVideoCreate[];
}

export interface ExerciseUpdate {
  revision: number;
  name?: string;
  exercise_type?: string;
  movement_pattern?: string | null;
  equipment?: string | null;
  muscle_groups?: string[] | null;
  instructions?: string | null;
  is_bodyweight?: boolean;
  status?: string;
}

export interface Exercise extends SyncMeta {
  name: string;
  exercise_type: string;
  movement_pattern?: string | null;
  equipment?: string | null;
  muscle_groups?: string[] | null;
  instructions?: string | null;
  is_bodyweight: boolean;
  status: string;
  videos: Record<string, unknown>[];
}

export interface WorkoutSetCreate {
  id?: string;
  order_index?: number;
  reps?: number | null;
  load_kg?: number | null;
  duration_seconds?: number | null;
  distance_m?: number | null;
  rpe?: number | null;
  rir?: number | null;
  rest_seconds?: number | null;
  notes?: string | null;
}

export interface WorkoutSessionExerciseCreate {
  id?: string;
  exercise_id?: string | null;
  exercise_name: string;
  order_index?: number;
  notes?: string | null;
  sets?: WorkoutSetCreate[];
}

export interface WorkoutSessionCreate {
  id?: string;
  started_at?: string | null;
  log_date?: string | null;
  timezone?: string;
  title?: string | null;
  session_type?: string;
  notes?: string | null;
  rpe?: number | null;
  exercises?: WorkoutSessionExerciseCreate[];
}

export interface WorkoutSession extends SyncMeta {
  started_at: string;
  ended_at?: string | null;
  log_date: string;
  timezone: string;
  title?: string | null;
  session_type: string;
  notes?: string | null;
  rpe?: number | null;
  status: string;
  exercises: Record<string, unknown>[];
}

// --- Daily summary ---

export interface DailySummary {
  date: string;
  profile_id: string;
  oura?: Record<string, unknown> | null;
  habits: HabitDailyStatus[];
  nutrition: NutritionDailyTotals;
  fasting?: FastSession | null;
  weight?: WeightEntry | null;
  workouts: Record<string, unknown>[];
}

// --- API client ---

export const dailyCoreApi = {
  // Profile
  getPrimaryProfile: () => v1Fetch<Profile>(`${V1}/profiles/primary`),

  // Habits
  createHabit: (body: HabitCreate) =>
    v1Fetch<Habit>(`${V1}/habits`, { method: "POST", ...jsonBody(body) }),

  listHabits: (params?: { status?: string }) =>
    v1Fetch<Habit[]>(`${V1}/habits${qs(params ?? {})}`),

  getHabit: (id: string) => v1Fetch<Habit>(`${V1}/habits/${id}`),

  updateHabit: (id: string, body: HabitUpdate) =>
    v1Fetch<Habit>(`${V1}/habits/${id}`, { method: "PATCH", ...jsonBody(body) }),

  archiveHabit: (id: string, revision: number) =>
    v1Fetch<Habit>(`${V1}/habits/${id}/archive${qs({ revision })}`, { method: "POST" }),

  createHabitEntry: (habitId: string, body: HabitEntryCreate) =>
    v1Fetch<HabitEntry>(`${V1}/habits/${habitId}/entries`, { method: "POST", ...jsonBody(body) }),

  listHabitEntries: (habitId: string, params?: { from?: string; to?: string }) =>
    v1Fetch<HabitEntry[]>(`${V1}/habits/${habitId}/entries${qs(params ?? {})}`),

  updateHabitEntry: (entryId: string, body: HabitEntryUpdate) =>
    v1Fetch<HabitEntry>(`${V1}/habits/entries/${entryId}`, { method: "PATCH", ...jsonBody(body) }),

  deleteHabitEntry: (entryId: string, revision: number) =>
    v1FetchOrNull<void>(`${V1}/habits/entries/${entryId}${qs({ revision })}`, { method: "DELETE" }),

  getHabitsDaily: (date: string) =>
    v1Fetch<HabitDailyStatus[]>(`${V1}/habits/daily/${date}`),

  // Nutrition — Foods
  createFood: (body: FoodCreate) =>
    v1Fetch<Food>(`${V1}/foods`, { method: "POST", ...jsonBody(body) }),

  listFoods: (params?: { q?: string }) =>
    v1Fetch<Food[]>(`${V1}/foods${qs(params ?? {})}`),

  getFood: (id: string) => v1Fetch<Food>(`${V1}/foods/${id}`),

  updateFood: (id: string, body: FoodUpdate) =>
    v1Fetch<Food>(`${V1}/foods/${id}`, { method: "PATCH", ...jsonBody(body) }),

  deleteFood: (id: string, revision: number) =>
    v1FetchOrNull<void>(`${V1}/foods/${id}${qs({ revision })}`, { method: "DELETE" }),

  addFoodServing: (foodId: string, body: FoodServingCreate) =>
    v1Fetch<FoodServing>(`${V1}/foods/${foodId}/servings`, { method: "POST", ...jsonBody(body) }),

  // Nutrition — Food diary
  createFoodDiaryEntry: (body: FoodDiaryEntryCreate) =>
    v1Fetch<FoodDiaryEntry>(`${V1}/food-diary`, { method: "POST", ...jsonBody(body) }),

  listFoodDiaryEntries: (params?: { day?: string; from?: string; to?: string }) =>
    v1Fetch<FoodDiaryEntry[]>(`${V1}/food-diary${qs(params ?? {})}`),

  updateFoodDiaryEntry: (id: string, body: FoodDiaryEntryUpdate) =>
    v1Fetch<FoodDiaryEntry>(`${V1}/food-diary/${id}`, { method: "PATCH", ...jsonBody(body) }),

  deleteFoodDiaryEntry: (id: string, revision: number) =>
    v1FetchOrNull<void>(`${V1}/food-diary/${id}${qs({ revision })}`, { method: "DELETE" }),

  // Nutrition — Recipes & saved meals
  createRecipe: (body: RecipeCreate) =>
    v1Fetch<Recipe>(`${V1}/recipes`, { method: "POST", ...jsonBody(body) }),

  getRecipe: (id: string) => v1Fetch<Recipe>(`${V1}/recipes/${id}`),

  createSavedMeal: (body: SavedMealCreate) =>
    v1Fetch<SavedMeal>(`${V1}/saved-meals`, { method: "POST", ...jsonBody(body) }),

  getSavedMeal: (id: string) => v1Fetch<SavedMeal>(`${V1}/saved-meals/${id}`),

  getNutritionDaily: (date: string) =>
    v1Fetch<NutritionDailyTotals>(`${V1}/nutrition/daily/${date}`),

  // Fasting
  startFast: (body: FastStart = {}) =>
    v1Fetch<FastSession>(`${V1}/fasting/start`, { method: "POST", ...jsonBody(body) }),

  endFast: (body: FastEnd) =>
    v1Fetch<FastSession>(`${V1}/fasting/end`, { method: "POST", ...jsonBody(body) }),

  getCurrentFast: () => v1Fetch<FastSession | null>(`${V1}/fasting/current`),

  getFastingHistory: (params?: { from?: string; to?: string }) =>
    v1Fetch<FastSession[]>(`${V1}/fasting/history${qs(params ?? {})}`),

  updateFast: (id: string, body: FastUpdate) =>
    v1Fetch<FastSession>(`${V1}/fasting/${id}`, { method: "PATCH", ...jsonBody(body) }),

  // Weight
  createWeightEntry: (body: WeightEntryCreate) =>
    v1Fetch<WeightEntry>(`${V1}/weight`, { method: "POST", ...jsonBody(body) }),

  listWeightEntries: (params?: { from?: string; to?: string }) =>
    v1Fetch<WeightEntry[]>(`${V1}/weight${qs(params ?? {})}`),

  getLatestWeight: () => v1Fetch<WeightEntry | null>(`${V1}/weight/latest`),

  getWeightTrend: () => v1Fetch<WeightTrend>(`${V1}/weight/trend`),

  updateWeightEntry: (id: string, body: WeightEntryUpdate) =>
    v1Fetch<WeightEntry>(`${V1}/weight/${id}`, { method: "PATCH", ...jsonBody(body) }),

  deleteWeightEntry: (id: string, revision: number) =>
    v1FetchOrNull<void>(`${V1}/weight/${id}${qs({ revision })}`, { method: "DELETE" }),

  // Workouts — Exercises
  createExercise: (body: ExerciseCreate) =>
    v1Fetch<Exercise>(`${V1}/exercises`, { method: "POST", ...jsonBody(body) }),

  listExercises: (params?: { q?: string; exercise_type?: string }) =>
    v1Fetch<Exercise[]>(`${V1}/exercises${qs(params ?? {})}`),

  getExercise: (id: string) => v1Fetch<Exercise>(`${V1}/exercises/${id}`),

  updateExercise: (id: string, body: ExerciseUpdate) =>
    v1Fetch<Exercise>(`${V1}/exercises/${id}`, { method: "PATCH", ...jsonBody(body) }),

  // Workouts — Sessions
  createWorkout: (body: WorkoutSessionCreate) =>
    v1Fetch<WorkoutSession>(`${V1}/workouts`, { method: "POST", ...jsonBody(body) }),

  listWorkouts: (params?: { from?: string; to?: string }) =>
    v1Fetch<WorkoutSession[]>(`${V1}/workouts${qs(params ?? {})}`),

  getWorkout: (id: string) => v1Fetch<WorkoutSession>(`${V1}/workouts/${id}`),

  completeWorkout: (id: string, revision: number) =>
    v1Fetch<WorkoutSession>(`${V1}/workouts/${id}/complete${qs({ revision })}`, { method: "POST" }),

  cancelWorkout: (id: string, revision: number) =>
    v1Fetch<WorkoutSession>(`${V1}/workouts/${id}/cancel${qs({ revision })}`, { method: "POST" }),

  // Daily summary
  getDailySummary: (date: string) => v1Fetch<DailySummary>(`${V1}/daily/${date}`),
};
