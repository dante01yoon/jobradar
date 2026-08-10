"use client";

import Link from "next/link";

import { useFilterNavigation } from "@/components/filter-navigation";

/**
 * A real anchor (middle-click and "open in new tab" keep working) that routes
 * plain left-clicks through the shared transition, so the results dim in place
 * instead of flashing.
 */
export function FilterLink({
  href,
  className,
  children,
  ...rest
}: React.ComponentProps<typeof Link>) {
  const { navigate } = useFilterNavigation();
  return (
    <Link
      href={href}
      className={className}
      onClick={(event) => {
        if (
          event.defaultPrevented ||
          event.metaKey ||
          event.ctrlKey ||
          event.shiftKey ||
          event.altKey ||
          event.button !== 0
        ) {
          return;
        }
        event.preventDefault();
        navigate(typeof href === "string" ? href : href.toString());
      }}
      {...rest}
    >
      {children}
    </Link>
  );
}
