import Link from "next/link";

import { StatusBadge } from "@/components/status-badge";
import type { CompanyOption } from "@/lib/api/companies";
import type { JobPostingView, PostingSearchHit } from "@/lib/api/types";
import { companyLabel, formatCareer, formatDate, formatRelative } from "@/lib/format";

export type PostingSummary = {
  id: number;
  companyId: number;
  title: string;
  description: string | null;
  location: string | null;
  careerMin: number | null;
  careerMax: number | null;
  employmentType: string | null;
  publishedAt: string | null;
  status: string;
};

export function toSummary(posting: JobPostingView | PostingSearchHit): PostingSummary {
  return {
    id: posting.id,
    companyId: posting.companyId,
    title: posting.title,
    description: posting.description,
    location: posting.location,
    careerMin: posting.careerMin,
    careerMax: posting.careerMax,
    employmentType: posting.employmentType,
    publishedAt: posting.publishedAt,
    status: posting.status,
  };
}

export function PostingCard({
  posting,
  companies,
}: {
  posting: PostingSummary;
  companies: CompanyOption[];
}) {
  const published = formatRelative(posting.publishedAt) ?? formatDate(posting.publishedAt);
  const snippet = posting.description?.replace(/\s+/g, " ").trim();

  return (
    <li className="jr-card group relative transition-colors hover:border-hairline-strong">
      <article className="flex flex-col gap-2 p-4">
        <div className="flex items-start justify-between gap-3">
          <h3 className="text-base font-semibold leading-snug text-ink">
            {/* Stretched link: the whole card is the hit target, but the DOM keeps a
                single real link so the accessible name stays the title. */}
            <Link href={`/postings/${posting.id}`} className="after:absolute after:inset-0">
              {posting.title}
            </Link>
          </h3>
          <StatusBadge status={posting.status} />
        </div>

        <p className="text-sm text-ink-secondary">
          {companyLabel(posting.companyId, companies)}
        </p>

        {snippet ? (
          <p className="line-clamp-2 text-sm leading-relaxed text-ink-muted">{snippet}</p>
        ) : null}

        <dl className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-ink-muted">
          <Fact label="지역" value={posting.location ?? "미표기"} />
          <Separator />
          <Fact label="경력" value={formatCareer(posting.careerMin, posting.careerMax)} />
          {posting.employmentType ? (
            <>
              <Separator />
              <Fact label="고용 형태" value={posting.employmentType} />
            </>
          ) : null}
          <Separator />
          <Fact label="게시" value={published} />
        </dl>
      </article>
    </li>
  );
}

function Fact({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center gap-1">
      <dt className="sr-only">{label}</dt>
      <dd>{value}</dd>
    </div>
  );
}

function Separator() {
  return (
    <span aria-hidden="true" className="text-hairline-strong">
      ·
    </span>
  );
}
