/**
 * Cyberpunk colorway definitions for Daily Core HUD theming.
 */

export const COLORWAY_IDS = [
  "circe",
  "ghost",
  "terminal_kittie",
  "night_city",
  "eva_command",
] as const;

export type ColorwayId = (typeof COLORWAY_IDS)[number];

export const DEFAULT_COLORWAY: ColorwayId = "circe";

export const COLORWAY_STORAGE_KEY = "aura-colorway";
export const LOW_STIMULATION_STORAGE_KEY = "aura-low-stimulation";

export interface ColorwayDefinition {
  id: ColorwayId;
  label: string;
  description: string;
  /** Hades Watch — warm amber on deep charcoal */
  preview: { primary: string; accent: string; surface: string };
}

export const COLORWAYS: Record<ColorwayId, ColorwayDefinition> = {
  circe: {
    id: "circe",
    label: "Circe",
    description: "Hades Watch — amber glow on volcanic ash",
    preview: { primary: "#e8a849", accent: "#ff6b35", surface: "#1a1410" },
  },
  ghost: {
    id: "ghost",
    label: "Ghost",
    description: "Pale cyan specter on midnight slate",
    preview: { primary: "#7ee8fa", accent: "#a0f0ff", surface: "#0d1117" },
  },
  terminal_kittie: {
    id: "terminal_kittie",
    label: "Terminal Kittie",
    description: "Neon magenta terminal on void black",
    preview: { primary: "#ff4d9d", accent: "#c44dff", surface: "#0a0a0f" },
  },
  night_city: {
    id: "night_city",
    label: "Night City",
    description: "Electric yellow on rain-slick chrome",
    preview: { primary: "#fcee0a", accent: "#00f0ff", surface: "#141820" },
  },
  eva_command: {
    id: "eva_command",
    label: "EVA Command",
    description: "Orange alert on NERV green-black",
    preview: { primary: "#ff6600", accent: "#39ff14", surface: "#0f1208" },
  },
};

export function isColorwayId(value: string): value is ColorwayId {
  return (COLORWAY_IDS as readonly string[]).includes(value);
}

export function loadStoredColorway(): ColorwayId {
  if (typeof localStorage === "undefined") return DEFAULT_COLORWAY;
  const stored = localStorage.getItem(COLORWAY_STORAGE_KEY);
  return stored && isColorwayId(stored) ? stored : DEFAULT_COLORWAY;
}

export function loadStoredLowStimulation(): boolean {
  if (typeof localStorage === "undefined") return false;
  return localStorage.getItem(LOW_STIMULATION_STORAGE_KEY) === "true";
}
