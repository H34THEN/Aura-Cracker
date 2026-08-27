import { useCallback, useEffect, useState } from "react";
import { format } from "date-fns";
import {
  dailyCoreApi,
  type Food,
  type FoodDiaryEntry,
  type NutritionDailyTotals,
} from "@/lib/dailyCoreApi";
import { HudPanel } from "@/components/hud/HudPanel";
import { MetricTile } from "@/components/hud/MetricTile";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Alert, AlertDescription } from "@/components/ui/alert";

interface NutritionPageProps {
  selectedDate: Date;
}

function nutrientValue(
  totals: Record<string, number | null | undefined>,
  key: string,
  entryCount: number
): { value: number | undefined; missing: boolean } {
  if (entryCount === 0) return { value: undefined, missing: true };
  const v = totals[key];
  if (v === null || v === undefined) return { value: 0, missing: false };
  return { value: v, missing: false };
}

export function NutritionPage({ selectedDate }: NutritionPageProps) {
  const dateStr = format(selectedDate, "yyyy-MM-dd");
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone;
  const [foods, setFoods] = useState<Food[]>([]);
  const [diary, setDiary] = useState<FoodDiaryEntry[]>([]);
  const [totals, setTotals] = useState<NutritionDailyTotals | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [search, setSearch] = useState("");
  const [newFoodName, setNewFoodName] = useState("");
  const [newFoodKcal, setNewFoodKcal] = useState("");
  const [recipeName, setRecipeName] = useState("");
  const [mealName, setMealName] = useState("");

  const refresh = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [f, d, t] = await Promise.all([
        dailyCoreApi.listFoods(search ? { q: search } : undefined),
        dailyCoreApi.listFoodDiaryEntries({ day: dateStr }),
        dailyCoreApi.getNutritionDaily(dateStr),
      ]);
      setFoods(f);
      setDiary(d);
      setTotals(t);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  }, [dateStr, search]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const handleCreateFood = async () => {
    if (!newFoodName.trim()) return;
    try {
      await dailyCoreApi.createFood({
        name: newFoodName.trim(),
        energy_kcal: newFoodKcal ? parseFloat(newFoodKcal) : undefined,
      });
      setNewFoodName("");
      setNewFoodKcal("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleLogFood = async (food: Food) => {
    try {
      await dailyCoreApi.createFoodDiaryEntry({
        logged_at: new Date().toISOString(),
        log_date: dateStr,
        timezone: tz,
        food_id: food.id,
        food_name_snapshot: food.name,
        nutrient_snapshot: {
          energy_kcal: food.energy_kcal,
          protein_g: food.protein_g,
          carbohydrate_g: food.carbohydrate_g,
          fat_g: food.fat_g,
        },
      });
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleDeleteDiary = async (entry: FoodDiaryEntry) => {
    try {
      await dailyCoreApi.deleteFoodDiaryEntry(entry.id, entry.revision);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleCreateRecipe = async () => {
    if (!recipeName.trim() || foods.length === 0) return;
    try {
      const food = foods[0];
      await dailyCoreApi.createRecipe({
        name: recipeName.trim(),
        ingredients: [
          {
            food_id: food.id,
            food_name: food.name,
            serving_amount: 1,
            serving_unit: "serving",
          },
        ],
      });
      setRecipeName("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const handleCreateSavedMeal = async () => {
    if (!mealName.trim() || foods.length === 0) return;
    try {
      const food = foods[0];
      await dailyCoreApi.createSavedMeal({
        name: mealName.trim(),
        items: [
          {
            food_id: food.id,
            food_name: food.name,
            serving_amount: 1,
            serving_unit: "serving",
          },
        ],
      });
      setMealName("");
      await refresh();
    } catch (e) {
      setError((e as Error).message);
    }
  };

  const entryCount = totals?.entry_count ?? 0;
  const t = totals?.totals ?? {};
  const kcal = nutrientValue(t, "energy_kcal", entryCount);
  const protein = nutrientValue(t, "protein_g", entryCount);
  const carbs = nutrientValue(t, "carbohydrate_g", entryCount);
  const fat = nutrientValue(t, "fat_g", entryCount);

  return (
    <div className="space-y-6">
      <SectionHeader
        title="Nutrition"
        description={`Food diary for ${format(selectedDate, "PPP")}`}
      />

      {error && (
        <Alert variant="destructive">
          <AlertDescription>{error}</AlertDescription>
        </Alert>
      )}

      <HudPanel>
        <SectionHeader title="Daily Totals" />
        <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
          <MetricTile label="Calories" value={kcal.value} unit="kcal" missing={kcal.missing} />
          <MetricTile label="Protein" value={protein.value} unit="g" missing={protein.missing} />
          <MetricTile label="Carbs" value={carbs.value} unit="g" missing={carbs.missing} />
          <MetricTile label="Fat" value={fat.value} unit="g" missing={fat.missing} />
        </div>
        {entryCount > 0 && kcal.value === 0 && !kcal.missing && (
          <p className="text-xs text-[hsl(var(--text-muted))] mt-2">
            Logged entries with zero recorded calories (not missing data).
          </p>
        )}
      </HudPanel>

      <HudPanel>
        <SectionHeader title="Food Diary" />
        {loading ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">Loading…</p>
        ) : diary.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No entries logged for this day.</p>
        ) : (
          <ul className="space-y-2">
            {diary.map((entry) => (
              <li key={entry.id} className="flex items-center justify-between gap-2 text-sm">
                <span>
                  {entry.food_name_snapshot}
                  {entry.meal_category && (
                    <span className="text-[hsl(var(--text-muted))]"> · {entry.meal_category}</span>
                  )}
                </span>
                <Button size="sm" variant="ghost" onClick={() => handleDeleteDiary(entry)}>
                  Remove
                </Button>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>

      <HudPanel>
        <SectionHeader title="Food Library" />
        <div className="flex gap-2 mb-4">
          <Input
            placeholder="Search foods…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <div className="grid gap-2 mb-4 max-w-md">
          <Label>Add food</Label>
          <div className="flex gap-2">
            <Input
              placeholder="Name"
              value={newFoodName}
              onChange={(e) => setNewFoodName(e.target.value)}
            />
            <Input
              placeholder="kcal"
              type="number"
              className="w-24"
              value={newFoodKcal}
              onChange={(e) => setNewFoodKcal(e.target.value)}
            />
            <Button onClick={handleCreateFood}>Add</Button>
          </div>
        </div>
        {foods.length === 0 ? (
          <p className="text-sm text-[hsl(var(--text-muted))]">No foods in library.</p>
        ) : (
          <ul className="space-y-2">
            {foods.map((food) => (
              <li key={food.id} className="flex items-center justify-between gap-2 text-sm">
                <span>
                  {food.name}
                  {food.energy_kcal != null && (
                    <span className="text-[hsl(var(--text-muted))]"> · {food.energy_kcal} kcal</span>
                  )}
                </span>
                <Button size="sm" variant="outline" onClick={() => handleLogFood(food)}>
                  Log today
                </Button>
              </li>
            ))}
          </ul>
        )}
      </HudPanel>

      <HudPanel>
        <SectionHeader title="Recipes & Saved Meals" />
        <div className="grid gap-4 md:grid-cols-2">
          <div className="flex gap-2">
            <Input
              placeholder="Recipe name"
              value={recipeName}
              onChange={(e) => setRecipeName(e.target.value)}
            />
            <Button variant="outline" onClick={handleCreateRecipe}>
              Create Recipe
            </Button>
          </div>
          <div className="flex gap-2">
            <Input
              placeholder="Saved meal name"
              value={mealName}
              onChange={(e) => setMealName(e.target.value)}
            />
            <Button variant="outline" onClick={handleCreateSavedMeal}>
              Save Meal
            </Button>
          </div>
        </div>
      </HudPanel>
    </div>
  );
}
