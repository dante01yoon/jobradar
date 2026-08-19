"use client";

import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useMemo, useTransition } from "react";

type FilterNavigation = {
  pending: boolean;
  navigate: (href: string) => void;
};

const Context = createContext<FilterNavigation | null>(null);

/**
 * Wraps a filter row and the content it scopes so a filter change can dim the
 * results in place instead of flashing a skeleton.
 */
export function FilterNavigationProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();

  const navigate = useCallback(
    (href: string) => {
      startTransition(() => {
        router.push(href, { scroll: false });
      });
    },
    [router],
  );

  const value = useMemo(() => ({ pending, navigate }), [pending, navigate]);
  return <Context.Provider value={value}>{children}</Context.Provider>;
}

export function useFilterNavigation(): FilterNavigation {
  const value = useContext(Context);
  if (value === null) {
    throw new Error("useFilterNavigation must be used inside a FilterNavigationProvider");
  }
  return value;
}

/** Holds the previous render at reduced opacity while a filter change is in flight. */
export function PendingRegion({
  children,
  className,
}: {
  children: React.ReactNode;
  className?: string;
}) {
  const { pending } = useFilterNavigation();
  return (
    <div className={className} data-pending={pending} aria-busy={pending}>
      {children}
    </div>
  );
}
