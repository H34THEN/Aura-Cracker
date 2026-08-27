import { cn } from "@/lib/utils";
import type { ReactNode } from "react";

type StatusVariant = "default" | "success" | "warning" | "danger" | "muted";

interface StatusChipProps {
  children: ReactNode;
  variant?: StatusVariant;
  className?: string;
}

const variantClasses: Record<StatusVariant, string> = {
  default: "border-[hsl(var(--accent-primary))] text-[hsl(var(--accent-primary))] bg-[hsl(var(--accent-primary)/0.1)]",
  success: "border-[hsl(var(--success))] text-[hsl(var(--success))] bg-[hsl(var(--success)/0.1)]",
  warning: "border-[hsl(var(--warning))] text-[hsl(var(--warning))] bg-[hsl(var(--warning)/0.1)]",
  danger: "border-[hsl(var(--danger))] text-[hsl(var(--danger))] bg-[hsl(var(--danger)/0.1)]",
  muted: "border-[hsl(var(--hud-line))] text-[hsl(var(--text-muted))] bg-[hsl(var(--muted)/0.3)]",
};

export function StatusChip({ children, variant = "default", className }: StatusChipProps) {
  return (
    <span
      className={cn(
        "inline-flex items-center rounded-full border px-2 py-0.5 text-xs font-medium uppercase tracking-wide",
        variantClasses[variant],
        className
      )}
    >
      {children}
    </span>
  );
}
