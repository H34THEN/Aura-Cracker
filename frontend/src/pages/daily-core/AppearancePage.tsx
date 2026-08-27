import { COLORWAYS, type ColorwayId } from "@/lib/colorways";
import { useColorway } from "@/components/colorway-provider";
import { HudPanel } from "@/components/hud/HudPanel";
import { SectionHeader } from "@/components/hud/SectionHeader";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { cn } from "@/lib/utils";
import { useTheme } from "@/components/theme-provider";
import { Button } from "@/components/ui/button";

export function AppearancePage() {
  const { colorway, setColorway, lowStimulation, setLowStimulation } = useColorway();
  const { theme, setTheme } = useTheme();

  return (
    <div className="space-y-6 max-w-2xl">
      <SectionHeader
        title="Appearance"
        description="Cyberpunk colorways and accessibility options"
      />

      <HudPanel>
        <SectionHeader title="Colorway" description="Choose a HUD theme for Daily Core" />
        <div className="grid gap-3 sm:grid-cols-2">
          {(Object.keys(COLORWAYS) as ColorwayId[]).map((id) => {
            const def = COLORWAYS[id];
            const selected = colorway === id;
            return (
              <button
                key={id}
                type="button"
                onClick={() => setColorway(id)}
                className={cn(
                  "rounded-lg border p-4 text-left transition-colors",
                  selected
                    ? "border-[hsl(var(--accent-primary))] hud-glow"
                    : "border-[hsl(var(--hud-line))] hover:border-[hsl(var(--accent-primary)/0.5)]"
                )}
              >
                <div className="flex items-center gap-2 mb-2">
                  <span
                    className="h-4 w-4 rounded-full"
                    style={{ background: def.preview.primary }}
                  />
                  <span
                    className="h-4 w-4 rounded-full"
                    style={{ background: def.preview.accent }}
                  />
                  <span
                    className="h-4 w-4 rounded-full border"
                    style={{ background: def.preview.surface }}
                  />
                </div>
                <div className="font-medium">{def.label}</div>
                <div className="text-xs text-[hsl(var(--text-muted))]">{def.description}</div>
              </button>
            );
          })}
        </div>
      </HudPanel>

      <HudPanel>
        <SectionHeader title="Base Theme" />
        <div className="flex gap-2">
          {(["dark", "light", "system"] as const).map((t) => (
            <Button
              key={t}
              size="sm"
              variant={theme === t ? "default" : "outline"}
              onClick={() => setTheme(t)}
            >
              {t.charAt(0).toUpperCase() + t.slice(1)}
            </Button>
          ))}
        </div>
      </HudPanel>

      <HudPanel>
        <div className="flex items-center justify-between gap-4">
          <div>
            <Label htmlFor="low-stimulation" className="text-base">
              Low stimulation
            </Label>
            <p className="text-sm text-[hsl(var(--text-muted))] mt-1">
              Disables glow effects and decorative HUD animations.
            </p>
          </div>
          <Switch
            id="low-stimulation"
            checked={lowStimulation}
            onCheckedChange={setLowStimulation}
          />
        </div>
      </HudPanel>
    </div>
  );
}
