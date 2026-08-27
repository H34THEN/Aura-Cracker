import { describe, it, expect } from "vitest";
import {
  COLORWAY_IDS,
  COLORWAYS,
  DEFAULT_COLORWAY,
  isColorwayId,
  loadStoredColorway,
  loadStoredLowStimulation,
} from "./colorways";

describe("colorways", () => {
  it("defines five colorways", () => {
    expect(COLORWAY_IDS).toHaveLength(5);
    expect(COLORWAY_IDS).toContain("circe");
    expect(COLORWAY_IDS).toContain("ghost");
    expect(COLORWAY_IDS).toContain("terminal_kittie");
    expect(COLORWAY_IDS).toContain("night_city");
    expect(COLORWAY_IDS).toContain("eva_command");
  });

  it("each colorway has label and preview", () => {
    for (const id of COLORWAY_IDS) {
      const def = COLORWAYS[id];
      expect(def.id).toBe(id);
      expect(def.label.length).toBeGreaterThan(0);
      expect(def.preview.primary).toMatch(/^#/);
    }
  });

  it("isColorwayId validates ids", () => {
    expect(isColorwayId("circe")).toBe(true);
    expect(isColorwayId("invalid")).toBe(false);
  });

  it("defaults to circe when storage unavailable", () => {
    expect(loadStoredColorway()).toBe(DEFAULT_COLORWAY);
    expect(loadStoredLowStimulation()).toBe(false);
  });
});
