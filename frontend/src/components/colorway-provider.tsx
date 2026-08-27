import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import {
  type ColorwayId,
  COLORWAY_STORAGE_KEY,
  DEFAULT_COLORWAY,
  loadStoredColorway,
  loadStoredLowStimulation,
  LOW_STIMULATION_STORAGE_KEY,
} from "@/lib/colorways";

interface ColorwayContextValue {
  colorway: ColorwayId;
  setColorway: (id: ColorwayId) => void;
  lowStimulation: boolean;
  setLowStimulation: (enabled: boolean) => void;
}

const ColorwayContext = createContext<ColorwayContextValue | undefined>(undefined);

export function ColorwayProvider({ children }: { children: ReactNode }) {
  const [colorway, setColorwayState] = useState<ColorwayId>(loadStoredColorway);
  const [lowStimulation, setLowStimulationState] = useState(loadStoredLowStimulation);

  useEffect(() => {
    const root = document.documentElement;
    root.setAttribute("data-colorway", colorway);
    root.toggleAttribute("data-low-stimulation", lowStimulation);
  }, [colorway, lowStimulation]);

  const setColorway = (id: ColorwayId) => {
    localStorage.setItem(COLORWAY_STORAGE_KEY, id);
    setColorwayState(id);
  };

  const setLowStimulation = (enabled: boolean) => {
    localStorage.setItem(LOW_STIMULATION_STORAGE_KEY, String(enabled));
    setLowStimulationState(enabled);
  };

  return (
    <ColorwayContext.Provider
      value={{
        colorway,
        setColorway,
        lowStimulation,
        setLowStimulation,
      }}
    >
      {children}
    </ColorwayContext.Provider>
  );
}

export function useColorway() {
  const ctx = useContext(ColorwayContext);
  if (!ctx) {
    throw new Error("useColorway must be used within ColorwayProvider");
  }
  return ctx;
}

/** Apply stored colorway before React hydrates to avoid flash */
export function applyStoredColorway() {
  const root = document.documentElement;
  root.setAttribute("data-colorway", loadStoredColorway() ?? DEFAULT_COLORWAY);
  if (loadStoredLowStimulation()) {
    root.setAttribute("data-low-stimulation", "");
  }
}
