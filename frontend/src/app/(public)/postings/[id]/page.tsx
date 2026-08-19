import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import { useFormatter, useTranslations } from "next-intl";
import { getTranslations } from "next-intl/server";

import { Notice } from "@/components/notice";
import { StatusBadge } from "@/components/status-badge";
import { listCompanies, type CompanyOption } from "@/lib/api/companies";
import { describeApiError } from "@/lib/api/describe-error";
import { getPosting } from "@/lib/api/postings";
import type { JobPostingView } from "@/lib/api/types";
import { companyLabel, formatCareer, formatDateTime, formatRelative } from "@/lib/format";

export const dynamic = "force-dynamic";

type Params = Promise<{ id: string }>;

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const t = await getTranslations("Metadata");
  const { id } = await params;
  const postingId = Number(id);
  if (!Number.isSafeInteger(postingId) || postingId < 1) {
    return { title: t("posting") };
  }
  try {
    const posting = await getPosting(postingId);
    return { title: posting?.title ?? t("posting") };
  } catch {
    return { title: t("posting") };
  }
}

export default async function PostingDetailPage({ params }: { params: Params }) {
  const { id } = await params;
  const postingId = Number(id);
  if (!Number.isSafeInteger(postingId) || postingId < 1) {
    notFound();
  }

  let posting: JobPostingView | null;
  try {
    posting = await getPosting(postingId);
  } catch (error) {
    const notice = await describeApiError(error);
    return (
      <div className="mx-auto max-w-3xl px-4 py-8">
        <Notice tone={notice.tone} title={notice.title}>
          <p>{notice.detail}</p>
        </Notice>
      </div>
    );
  }

  if (posting === null) {
    notFound();
  }

  const companies = await listCompanies();

  return <PostingDetail posting={posting} companies={companies} />;
}

function PostingDetail({
  posting,
  companies,
}: {
  posting: JobPostingView;
  companies: CompanyOption[];
}) {
  const t = useTranslations("Posting");
  const common = useTranslations("Common");
  const career = useTranslations("Career");
  const company = useTranslations("Company");
  const format = useFormatter();

  const published = formatRelative(format, posting.publishedAt);

  return (
    <article className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:py-8">
      <nav aria-label={t("breadcrumb")}>
        <Link
          href="/"
          className="inline-flex items-center gap-1 text-sm text-ink-secondary transition-colors hover:text-ink"
        >
          <span aria-hidden="true">←</span> {common("toSearch")}
        </Link>
      </nav>

      <header className="flex flex-col gap-3">
        <div className="flex flex-wrap items-center gap-2">
          <StatusBadge status={posting.status} />
          {posting.employmentType ? (
            <span className="rounded-full border border-hairline px-2 py-0.5 text-xs text-ink-secondary">
              {posting.employmentType}
            </span>
          ) : null}
        </div>
        <h1 className="text-2xl font-semibold leading-tight tracking-tight text-ink sm:text-3xl">
          {posting.title}
        </h1>
        <p className="text-sm text-ink-secondary">
          <Link
            href={`/?companyId=${posting.companyId}`}
            className="font-medium text-accent underline-offset-4 hover:underline"
          >
            {companyLabel(company, posting.companyId, companies)}
          </Link>
          {published ? (
            <span className="text-ink-muted">{t("publishedRelative", { published })}</span>
          ) : null}
        </p>
      </header>

      <dl className="jr-card grid grid-cols-1 gap-px overflow-hidden bg-hairline sm:grid-cols-2">
        <Detail label={t("location")} value={posting.location ?? t("locationUnknown")} />
        <Detail
          label={t("career")}
          value={formatCareer(career, posting.careerMin, posting.careerMax)}
        />
        <Detail label={t("publishedAt")} value={formatDateTime(format, posting.publishedAt)} />
        <Detail label={t("expiresAt")} value={formatDateTime(format, posting.expiresAt)} />
      </dl>

      <section className="flex flex-col gap-2">
        <h2 className="text-sm font-semibold text-ink">{t("bodyHeading")}</h2>
        {posting.description?.trim() ? (
          // Rendered as text, never as markup: the body is external, untrusted input.
          <p className="whitespace-pre-wrap text-sm leading-relaxed text-ink-secondary">
            {posting.description}
          </p>
        ) : (
          <p className="text-sm text-ink-muted">{t("bodyEmpty")}</p>
        )}
      </section>

      <footer className="border-t border-hairline pt-4 text-xs text-ink-muted">
        <p>
          {t("meta", {
            id: posting.id,
            version: posting.postingVersion,
            updatedAt: formatDateTime(format, posting.updatedAt),
          })}
        </p>
        <p className="mt-1">{t("versionNote")}</p>
      </footer>
    </article>
  );
}

function Detail({ label, value }: { label: string; value: string }) {
  return (
    <div className="bg-surface px-4 py-3">
      <dt className="text-xs text-ink-muted">{label}</dt>
      <dd className="mt-0.5 text-sm text-ink">{value}</dd>
    </div>
  );
}
