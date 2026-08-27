"""Nutrition domain API tests."""

from __future__ import annotations


def test_manual_food_and_diary(app_client):
    food = app_client.post(
        "/api/v1/foods",
        json={
            "name": "Oats",
            "energy_kcal": 150,
            "protein_g": 5,
            "carbohydrate_g": 27,
            "fat_g": 3,
            "fiber_g": 4,
            "sugar_g": None,
            "extra_nutrients": {
                "iron": {"amount": 1.5, "unit": "mg"},
            },
        },
    ).json()
    assert food["sugar_g"] is None
    assert food["extra_nutrients"]["iron"]["amount"] == 1.5

    diary = app_client.post(
        "/api/v1/food-diary",
        json={
            "logged_at": "2024-06-01T08:00:00Z",
            "log_date": "2024-06-01",
            "timezone": "UTC",
            "food_id": food["id"],
            "serving_amount": 2,
            "serving_unit": "cup",
        },
    )
    assert diary.status_code == 201
    snap = diary.json()["nutrient_snapshot"]
    assert snap["energy_kcal"] == 300
    assert snap["extra"]["iron"]["amount"] == 3.0


def test_diary_snapshot_immutable_after_food_edit(app_client):
    food = app_client.post(
        "/api/v1/foods",
        json={"name": "Banana", "energy_kcal": 100, "protein_g": 1},
    ).json()
    diary = app_client.post(
        "/api/v1/food-diary",
        json={
            "logged_at": "2024-06-01T12:00:00Z",
            "log_date": "2024-06-01",
            "timezone": "UTC",
            "food_id": food["id"],
            "serving_amount": 1,
            "serving_unit": "each",
        },
    ).json()
    original_kcal = diary["nutrient_snapshot"]["energy_kcal"]

    app_client.patch(
        f"/api/v1/foods/{food['id']}",
        json={"revision": food["revision"], "energy_kcal": 200},
    )
    reread = app_client.get(f"/api/v1/food-diary?day=2024-06-01").json()[0]
    assert reread["nutrient_snapshot"]["energy_kcal"] == original_kcal


def test_recipe_totals(app_client):
    oats = app_client.post(
        "/api/v1/foods",
        json={"name": "Oats", "energy_kcal": 100, "protein_g": 4},
    ).json()
    milk = app_client.post(
        "/api/v1/foods",
        json={"name": "Milk", "energy_kcal": 50, "protein_g": 3},
    ).json()
    recipe = app_client.post(
        "/api/v1/recipes",
        json={
            "name": "Breakfast bowl",
            "servings_yield": 2,
            "ingredients": [
                {
                    "food_id": oats["id"],
                    "food_name": "Oats",
                    "serving_amount": 1,
                    "serving_unit": "cup",
                },
                {
                    "food_id": milk["id"],
                    "food_name": "Milk",
                    "serving_amount": 1,
                    "serving_unit": "cup",
                },
            ],
        },
    ).json()
    assert recipe["nutrient_totals"]["energy_kcal"] == 150
    assert recipe["per_serving"]["energy_kcal"] == 75


def test_saved_meal_totals(app_client):
    egg = app_client.post(
        "/api/v1/foods",
        json={"name": "Egg", "energy_kcal": 70, "protein_g": 6},
    ).json()
    meal = app_client.post(
        "/api/v1/saved-meals",
        json={
            "name": "Quick breakfast",
            "items": [
                {
                    "food_id": egg["id"],
                    "food_name": "Egg",
                    "serving_amount": 2,
                    "serving_unit": "each",
                }
            ],
        },
    ).json()
    assert meal["nutrient_totals"]["energy_kcal"] == 140


def test_daily_nutrition_totals(app_client):
    app_client.post(
        "/api/v1/food-diary",
        json={
            "logged_at": "2024-06-02T09:00:00Z",
            "log_date": "2024-06-02",
            "timezone": "UTC",
            "food_name_snapshot": "Snack",
            "nutrient_snapshot": {"energy_kcal": 250, "protein_g": 10},
            "serving_amount": 1,
            "serving_unit": "serving",
        },
    )
    totals = app_client.get("/api/v1/nutrition/daily/2024-06-02").json()
    assert totals["totals"]["energy_kcal"] == 250
    assert totals["entry_count"] == 1
