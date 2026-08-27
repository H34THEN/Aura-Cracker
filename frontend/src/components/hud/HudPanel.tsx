import { cn } from "@/lib/utils";
import type { ReactNode } from "react";

interface HudPanelProps {
  children: ReactNode;
  className?: string;
  glow?: boolean;
}

export function HudPanel({ children, className, glow = true }: HudPanelProps) {
  return (
    <div
      className={cn(
        "rounded-lg border border-[hsl(var(--hud-line))] bg-[hsl(var(--surface-elevated))] p-4",
        glow && "hud-glow",
        className
      )}
    >
      {children}
    </div>
  );
}
