import React, { useMemo, useState } from 'react';
import {
  AlertTriangle,
  Bookmark,
  ChefHat,
  Droplets,
  Heart,
  Plus,
  RefreshCw,
  Sparkles,
  Trash2,
} from 'lucide-react';
import { CircularGauge, OwnerVaultPromptBanner } from '../components/HolographicPrimitives';
import { useArise } from '../context/AriseContext';
import { getLastNDates, getTodayDateKey } from '../engine/rpgEngine';
import { useNotifications } from '../hooks/useNotifications';
import { callAiMeals, getOwnerToken } from '../services/apiClient';

interface GeneratedRecipe {
  title: string;
  mealType: string;
  prepMinutes: number;
  dietType: string;
  nutritionSummary: string;
  ingredientsUsed: string[];
  extraStaples?: string[];
  steps: string[];
  hydrationTip?: string;
}

export const NutritionScreen: React.FC = () => {
  const { meals, saveMealRecipe, toggleMealFavorite, removeSavedMeal, setScreen } = useArise();
  const [filterFav, setFilterFav] = useState(false);
  const [showQuickLog, setShowQuickLog] = useState(false);
  const [mealTitle, setMealTitle] = useState('');
  const [mealType, setMealType] = useState('Lunch');
  const [dietType, setDietType] = useState('Balanced');
  const [notes, setNotes] = useState('');

  const filtered = filterFav ? meals.filter((m) => m.favorite) : meals;

  const handleQuickLog = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!mealTitle.trim()) return;
    await saveMealRecipe({
      title: mealTitle.trim(),
      mealType,
      dietType,
      prepMinutes: 20,
      nutritionSummary: notes.trim() || 'Balanced protein, complex carbs, and vegetables',
      ingredientsUsed: [],
      steps: [],
      favorite: false,
      dateKey: getTodayDateKey(),
    });
    setMealTitle('');
    setNotes('');
    setShowQuickLog(false);
  };

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Nutrition</h1>
          <p className="text-xs text-[#8B9BB4]">Balanced recovery nutrition &amp; saved recipes</p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('meal_generator')}
          className="min-h-[44px] px-4 rounded-xl bg-[#42BFFF] text-[#080B12] text-xs font-semibold flex items-center gap-2 shrink-0"
        >
          <Sparkles className="w-4 h-4" />
          <span>AI Meal Generator</span>
        </button>
      </div>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="font-display text-base font-semibold text-white">Daily Fueling Standard</h2>
          <button
            type="button"
            onClick={() => setShowQuickLog((v) => !v)}
            className="min-h-[40px] px-3 rounded-xl arise-glass text-xs text-[#91E8FF] flex items-center gap-1.5"
          >
            <Plus className="w-3.5 h-3.5" />
            <span>Log Meal</span>
          </button>
        </div>
        <p className="text-xs text-[#8B9BB4] leading-relaxed">
          Prioritize steady whole-food meals combining quality protein, fiber-rich vegetables, healthy fats, and sustained hydration. ARISE avoids crash diets or restrictive targets.
        </p>

        {showQuickLog && (
          <form onSubmit={(e) => void handleQuickLog(e)} className="pt-2 space-y-3 border-t border-[#42BFFF]/15">
            <input
              type="text"
              value={mealTitle}
              onChange={(e) => setMealTitle(e.target.value)}
              placeholder="Meal name (e.g., Grilled Tofu & Quinoa Bowl)"
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
            />
            <div className="grid grid-cols-2 gap-2">
              <select
                value={mealType}
                onChange={(e) => setMealType(e.target.value)}
                className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
              >
                <option>Breakfast</option>
                <option>Lunch</option>
                <option>Dinner</option>
                <option>Snack</option>
              </select>
              <select
                value={dietType}
                onChange={(e) => setDietType(e.target.value)}
                className="min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
              >
                <option>Balanced</option>
                <option>Vegetarian</option>
                <option>Non-Vegetarian</option>
                <option>Vegan</option>
              </select>
            </div>
            <input
              type="text"
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Summary notes (optional)"
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
            />
            <button
              type="submit"
              className="w-full min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-xs"
            >
              Save Logged Meal (+50 XP)
            </button>
          </form>
        )}
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="font-display text-lg font-semibold text-white">Saved Recipes &amp; History</h3>
          <div className="flex items-center gap-1 p-1 rounded-xl bg-[#080B12]">
            <button
              type="button"
              onClick={() => setFilterFav(false)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium ${
                !filterFav ? 'bg-[#42BFFF]/20 text-[#91E8FF]' : 'text-[#8B9BB4]'
              }`}
            >
              All ({meals.length})
            </button>
            <button
              type="button"
              onClick={() => setFilterFav(true)}
              className={`px-3 py-1.5 rounded-lg text-xs font-medium ${
                filterFav ? 'bg-[#42BFFF]/20 text-[#91E8FF]' : 'text-[#8B9BB4]'
              }`}
            >
              Favorites
            </button>
          </div>
        </div>

        {filtered.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">
            No saved meals yet. Use the AI Meal Generator or log a balanced meal above.
          </p>
        ) : (
          <div className="space-y-3">
            {filtered.map((meal) => (
              <div
                key={meal.id}
                className="rounded-xl bg-[#080B12]/70 border border-[#42BFFF]/15 p-4 space-y-2"
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h4 className="text-sm font-semibold text-white">{meal.title}</h4>
                    <p className="text-[11px] text-[#8B9BB4]">
                      {meal.mealType} · {meal.dietType} · {meal.prepMinutes}m · {meal.dateKey}
                    </p>
                  </div>
                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      onClick={() => void toggleMealFavorite(meal.id)}
                      className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg hover:bg-white/5"
                      aria-label="Toggle favorite"
                    >
                      <Heart
                        className={`w-4 h-4 ${meal.favorite ? 'fill-[#42BFFF] text-[#42BFFF]' : 'text-[#8B9BB4]'}`}
                      />
                    </button>
                    <button
                      type="button"
                      onClick={() => void removeSavedMeal(meal.id)}
                      className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-lg hover:bg-white/5 text-[#8B9BB4] hover:text-rose-400"
                      aria-label="Delete meal"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
                {meal.nutritionSummary && (
                  <p className="text-xs text-[#91E8FF]">{meal.nutritionSummary}</p>
                )}
                {meal.steps.length > 0 && (
                  <ol className="text-xs text-[#8B9BB4] list-decimal list-inside space-y-1 pt-1">
                    {meal.steps.slice(0, 4).map((s, idx) => (
                      <li key={idx}>{s}</li>
                    ))}
                  </ol>
                )}
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};

export const MealGeneratorScreen: React.FC = () => {
  const { saveMealRecipe, setScreen } = useArise();
  const [ingredientInput, setIngredientInput] = useState('');
  const [ingredients, setIngredients] = useState<string[]>(['Eggs', 'Spinach', 'Oats']);
  const [diet, setDiet] = useState<'Vegetarian' | 'Non-Vegetarian' | 'Vegan' | 'Balanced'>('Balanced');
  const [allergies, setAllergies] = useState('');
  const [mealType, setMealType] = useState('Lunch');
  const [maxMinutes, setMaxMinutes] = useState(25);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [recipes, setRecipes] = useState<GeneratedRecipe[]>([]);
  const [savedNotice, setSavedNotice] = useState<string | null>(null);

  const addIngredient = () => {
    const clean = ingredientInput.trim();
    if (!clean || ingredients.includes(clean)) return;
    setIngredients((prev) => [...prev, clean]);
    setIngredientInput('');
  };

  const handleGenerate = async () => {
    setLoading(true);
    setError(null);
    setSavedNotice(null);
    try {
      const res = await callAiMeals({
        ingredients,
        diet,
        allergies,
        mealType,
        maxMinutes,
      });
      const cleaned = res.text.trim().replace(/^```(?:json)?\s*/i, '').replace(/\s*```$/, '').trim();
      const parsed = JSON.parse(cleaned) as { recipes?: GeneratedRecipe[] };
      if (!parsed.recipes?.length) {
        throw new Error('The AI provider did not return structured recipes.');
      }
      setRecipes(parsed.recipes);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to generate meals.');
    } finally {
      setLoading(false);
    }
  };

  const handleSave = async (recipe: GeneratedRecipe) => {
    await saveMealRecipe({
      title: recipe.title,
      mealType: recipe.mealType || mealType,
      dietType: recipe.dietType || diet,
      prepMinutes: Number(recipe.prepMinutes) || maxMinutes,
      nutritionSummary: recipe.nutritionSummary || '',
      ingredientsUsed: recipe.ingredientsUsed || ingredients,
      steps: recipe.steps || [],
      favorite: true,
      dateKey: getTodayDateKey(),
    });
    setSavedNotice(`Saved "${recipe.title}" to your Nutrition Library.`);
  };

  const isLocked = !getOwnerToken();

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">AI Meal Generator</h1>
          <p className="text-xs text-[#8B9BB4]">Prioritizes ingredients you actually have</p>
        </div>
        <button
          type="button"
          onClick={() => setScreen('nutrition')}
          className="min-h-[44px] px-3.5 rounded-xl arise-glass text-xs text-[#91E8FF]"
        >
          Saved Meals
        </button>
      </div>

      {isLocked && (
        <OwnerVaultPromptBanner
          title="Unlock AI Vault for Live Meal Generation"
          message="Meal generation calls your configured Gemini, Claude, or OpenAI provider securely on the backend."
          onOpenControlCenter={() => setScreen('ai_control')}
        />
      )}

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <div className="space-y-2">
          <label htmlFor="ing-input" className="text-xs font-medium text-white block">
            Available Ingredients
          </label>
          <div className="flex gap-2">
            <input
              id="ing-input"
              type="text"
              value={ingredientInput}
              onChange={(e) => setIngredientInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  addIngredient();
                }
              }}
              placeholder="Add ingredient (e.g., Chicken, Chickpeas, Rice)"
              className="flex-1 min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
            />
            <button
              type="button"
              onClick={addIngredient}
              className="min-h-[44px] px-4 rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-xs font-semibold text-[#91E8FF]"
            >
              Add
            </button>
          </div>
          <div className="flex flex-wrap gap-2 pt-1">
            {ingredients.map((item) => (
              <button
                key={item}
                type="button"
                onClick={() => setIngredients((prev) => prev.filter((x) => x !== item))}
                className="min-h-[36px] px-3 rounded-xl bg-[#080B12] border border-[#42BFFF]/25 text-xs text-white flex items-center gap-1.5"
              >
                <span>{item}</span>
                <span className="text-[#8B9BB4]">×</span>
              </button>
            ))}
          </div>
        </div>

        <div className="grid grid-cols-2 gap-3">
          <div className="space-y-1.5">
            <label className="text-xs text-[#8B9BB4] block">Preference</label>
            <select
              value={diet}
              onChange={(e) => setDiet(e.target.value as typeof diet)}
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option value="Balanced">Balanced</option>
              <option value="Vegetarian">Vegetarian</option>
              <option value="Non-Vegetarian">Non-Vegetarian</option>
              <option value="Vegan">Vegan</option>
            </select>
          </div>
          <div className="space-y-1.5">
            <label className="text-xs text-[#8B9BB4] block">Meal Type</label>
            <select
              value={mealType}
              onChange={(e) => setMealType(e.target.value)}
              className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 text-xs text-white"
            >
              <option>Breakfast</option>
              <option>Lunch</option>
              <option>Dinner</option>
              <option>Snack</option>
            </select>
          </div>
        </div>

        <div className="space-y-1.5">
          <label htmlFor="allergy-input" className="text-xs text-[#8B9BB4] block">
            Allergies or Exclusions (Optional)
          </label>
          <input
            id="allergy-input"
            type="text"
            value={allergies}
            onChange={(e) => setAllergies(e.target.value)}
            placeholder="e.g., peanuts, shellfish, lactose"
            className="w-full min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3.5 text-sm text-white"
          />
        </div>

        <div className="space-y-1.5">
          <div className="flex justify-between text-xs">
            <span className="text-[#8B9BB4]">Max Cooking Time</span>
            <span className="font-mono-tabular text-[#91E8FF]">{maxMinutes} min</span>
          </div>
          <input
            type="range"
            min={10}
            max={60}
            step={5}
            value={maxMinutes}
            onChange={(e) => setMaxMinutes(Number(e.target.value))}
            className="w-full accent-[#42BFFF]"
          />
        </div>

        <button
          type="button"
          disabled={loading || ingredients.length === 0}
          onClick={() => void handleGenerate()}
          className="w-full min-h-[48px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2 hover:bg-[#91E8FF] transition-colors disabled:opacity-50"
        >
          <ChefHat className="w-4 h-4" />
          <span>{loading ? 'Generating Recipes...' : recipes.length ? 'Generate Alternative Recipes' : 'Generate Meals'}</span>
        </button>

        {error && (
          <div className="rounded-xl bg-amber-500/10 border border-amber-400/35 p-3 text-xs text-amber-200 flex items-start gap-2">
            <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        {savedNotice && <p className="text-xs text-[#91E8FF]">{savedNotice}</p>}
      </section>

      {recipes.length > 0 && (
        <div className="space-y-4">
          {recipes.map((recipe, idx) => (
            <section key={idx} className="arise-glass-elevated rounded-2xl p-5 space-y-3">
              <div className="flex items-start justify-between gap-3">
                <div>
                  <h2 className="font-display text-lg font-bold text-white">{recipe.title}</h2>
                  <p className="text-xs text-[#8B9BB4]">
                    {recipe.mealType} · {recipe.prepMinutes} min · {recipe.dietType}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => void handleSave(recipe)}
                  className="min-h-[40px] px-3 rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-xs font-medium text-[#91E8FF] flex items-center gap-1.5 shrink-0"
                >
                  <Bookmark className="w-3.5 h-3.5" />
                  <span>Save</span>
                </button>
              </div>
              <p className="text-xs text-[#91E8FF]">{recipe.nutritionSummary}</p>
              <div className="text-xs text-[#8B9BB4]">
                <span className="text-white font-medium">Ingredients: </span>
                {[...(recipe.ingredientsUsed ?? []), ...(recipe.extraStaples ?? [])].join(', ')}
              </div>
              <ol className="text-xs text-[#D8E6F8] list-decimal list-inside space-y-1.5">
                {recipe.steps.map((step, sIdx) => (
                  <li key={sIdx}>{step}</li>
                ))}
              </ol>
              <button
                type="button"
                onClick={() => void handleGenerate()}
                className="min-h-[40px] px-3 rounded-xl arise-glass text-xs text-[#8B9BB4] hover:text-white inline-flex items-center gap-1.5"
              >
                <RefreshCw className="w-3.5 h-3.5" />
                <span>Generate Alternative</span>
              </button>
            </section>
          ))}
        </div>
      )}
    </div>
  );
};

export const HydrationScreen: React.FC = () => {
  const { profile, hydration, addWaterIntake, removeWaterEntry, updateProfileSettings } = useArise();
  const { prefs, setPrefs, requestPermission } = useNotifications();
  const [customMl, setCustomMl] = useState(300);

  const today = getTodayDateKey();
  const todayLogs = hydration.filter((h) => h.dateKey === today);
  const todayTotal = todayLogs.reduce((sum, h) => sum + h.amountMl, 0);
  const pct = Math.min(100, Math.round((todayTotal / Math.max(1000, profile.hydrationTargetMl)) * 100));

  const last7Days = useMemo(() => {
    const keys = getLastNDates(7);
    return keys.map((k) => ({
      day: k.slice(5),
      ml: hydration.filter((h) => h.dateKey === k).reduce((s, h) => s + h.amountMl, 0),
    }));
  }, [hydration]);

  const maxWeekMl = Math.max(profile.hydrationTargetMl, ...last7Days.map((d) => d.ml), 1000);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">Hydration System</h1>
        <p className="text-xs text-[#8B9BB4]">
          Personalized daily target: {profile.hydrationTargetMl.toLocaleString()} ml
        </p>
      </div>

      <section className="arise-glass-elevated rounded-2xl p-6 flex flex-col items-center gap-5">
        <CircularGauge
          value={todayTotal}
          max={profile.hydrationTargetMl}
          size={156}
          strokeWidth={11}
          centerLabel={`${pct}%`}
          subLabel={`${todayTotal} / ${profile.hydrationTargetMl} ml`}
        />

        <div className="grid grid-cols-4 gap-2 w-full">
          {[200, 350, 500, 750].map((ml) => (
            <button
              key={ml}
              type="button"
              onClick={() => void addWaterIntake(ml, `${ml} ml Serving`)}
              className="min-h-[46px] rounded-xl bg-[#42BFFF]/15 border border-[#42BFFF]/35 text-xs font-mono-tabular font-semibold text-[#91E8FF] hover:bg-[#42BFFF]/25 transition-colors"
            >
              +{ml}ml
            </button>
          ))}
        </div>

        <div className="flex gap-2 w-full">
          <input
            type="number"
            min={50}
            max={2000}
            step={50}
            value={customMl}
            onChange={(e) => setCustomMl(Number(e.target.value))}
            className="w-28 min-h-[44px] rounded-xl bg-[#080B12] border border-[#42BFFF]/20 px-3 font-mono-tabular text-sm text-white"
          />
          <button
            type="button"
            onClick={() => void addWaterIntake(customMl, 'Custom Serving')}
            className="flex-1 min-h-[44px] rounded-xl bg-[#42BFFF] text-[#080B12] font-semibold text-sm flex items-center justify-center gap-2"
          >
            <Droplets className="w-4 h-4" />
            <span>Log Custom Serving</span>
          </button>
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <h2 className="font-display text-base font-semibold text-white">Target &amp; Reminder Controls</h2>
        <div className="space-y-2">
          <div className="flex justify-between text-xs">
            <span className="text-[#8B9BB4]">Adjust Daily Target</span>
            <span className="font-mono-tabular text-[#91E8FF]">{profile.hydrationTargetMl} ml</span>
          </div>
          <input
            type="range"
            min={1500}
            max={4500}
            step={100}
            value={profile.hydrationTargetMl}
            onChange={(e) => void updateProfileSettings({ hydrationTargetMl: Number(e.target.value) })}
            className="w-full accent-[#42BFFF]"
          />
        </div>

        <div className="flex items-center justify-between pt-1">
          <div>
            <span className="text-sm font-medium text-white block">Hydration Reminders</span>
            <span className="text-xs text-[#8B9BB4]">
              {prefs.enabled ? `Every ${prefs.hydrationIntervalMin} min` : 'Disabled'}
            </span>
          </div>
          <button
            type="button"
            onClick={() => {
              if (!prefs.enabled) {
                void requestPermission();
              } else {
                setPrefs((p) => ({ ...p, enabled: false }));
              }
            }}
            className={`min-h-[44px] px-4 rounded-xl text-xs font-semibold ${
              prefs.enabled
                ? 'bg-[#42BFFF]/20 border border-[#42BFFF] text-[#91E8FF]'
                : 'arise-glass text-[#8B9BB4]'
            }`}
          >
            {prefs.enabled ? 'Enabled' : 'Enable'}
          </button>
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-4">
        <h2 className="font-display text-base font-semibold text-white">7-Day Hydration History</h2>
        <div className="grid grid-cols-7 gap-2 items-end h-28 pt-2">
          {last7Days.map((d) => {
            const hPct = Math.max(6, Math.round((d.ml / maxWeekMl) * 100));
            return (
              <div key={d.day} className="flex flex-col items-center gap-1.5 h-full justify-end">
                <div className="w-full bg-[#080B12] rounded-md h-20 flex items-end overflow-hidden border border-[#42BFFF]/10">
                  <div
                    className="w-full bg-[#42BFFF]/80 rounded-t-sm"
                    style={{ height: `${hPct}%` }}
                  />
                </div>
                <span className="font-mono-tabular text-[10px] text-[#8B9BB4]">{d.day}</span>
              </div>
            );
          })}
        </div>
      </section>

      <section className="arise-glass rounded-2xl p-5 space-y-3">
        <h3 className="font-display text-base font-semibold text-white">Today’s Intake Log</h3>
        {todayLogs.length === 0 ? (
          <p className="text-xs text-[#8B9BB4]">No water logged today yet.</p>
        ) : (
          <div className="divide-y divide-[#42BFFF]/10">
            {todayLogs.map((entry) => (
              <div key={entry.id} className="py-2 flex items-center justify-between">
                <div>
                  <span className="text-sm text-white">{entry.label}</span>
                  <span className="text-xs text-[#8B9BB4] block font-mono-tabular">
                    {new Date(entry.createdAtMs).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                  </span>
                </div>
                <div className="flex items-center gap-2">
                  <span className="font-mono-tabular text-xs text-[#91E8FF]">{entry.amountMl} ml</span>
                  <button
                    type="button"
                    onClick={() => void removeWaterEntry(entry.id)}
                    className="min-w-[40px] min-h-[40px] flex items-center justify-center text-[#8B9BB4] hover:text-rose-400"
                    aria-label="Remove water entry"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
};
