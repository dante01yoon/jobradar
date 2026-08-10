import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";

import { Notice } from "@/components/notice";
import { StatusBadge } from "@/components/status-badge";
import { listCompanies } from "@/lib/api/companies";
import { describeApiError } from "@/lib/api/describe-error";
import { getPosting } from "@/lib/api/postings";
import type { JobPostingView } from "@/lib/api/types";
import { companyLabel, formatCareer, formatDateTime, formatRelative } from "@/lib/format";

export const dynamic = "force-dynamic";

type Params = Promise<{ id: string }>;

export async function generateMetadata({ params }: { params: Params }): Promise<Metadata> {
  const { id } = await params;
  const postingId = Number(id);
  if (!Number.isSafeInteger(postingId) || postingId < 1) {
    return { title: "공고" };
  }
  try {
    const posting = await getPosting(postingId);
    return { title: posting?.title ?? "공고" };
  } catch {
    return { title: "공고" };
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
    const notice = describeApiError(error);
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
  const published = formatRelative(posting.publishedAt);

  return (
    <article className="mx-auto flex max-w-3xl flex-col gap-6 px-4 py-6 sm:py-8">
      <nav aria-label="이동 경로">
        <Link
          href="/"
          className="inline-flex items-center gap-1 text-sm text-ink-secondary transition-colors hover:text-ink"
        >
          <span aria-hidden="true">←</span> 공고 검색으로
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
            {companyLabel(posting.companyId, companies)}
          </Link>
          {published ? <span className="text-ink-muted"> · {published} 게시</span> : null}
        </p>
      </header>

      <dl className="jr-card grid grid-cols-1 gap-px overflow-hidden bg-hairline sm:grid-cols-2">
        <Detail label="지역" value={posting.location ?? "미표기"} />
        <Detail label="경력" value={formatCareer(posting.careerMin, posting.careerMax)} />
        <Detail label="게시일" value={formatDateTime(posting.publishedAt)} />
        <Detail label="마감일" value={formatDateTime(posting.expiresAt)} />
      </dl>

      <section className="flex flex-col gap-2">
        <h2 className="text-sm font-semibold text-ink">공고 내용</h2>
        {posting.description?.trim() ? (
          // Rendered as text, never as markup: the body is external, untrusted input.
          <p className="whitespace-pre-wrap text-sm leading-relaxed text-ink-secondary">
            {posting.description}
          </p>
        ) : (
          <p className="text-sm text-ink-muted">수집된 본문이 없습니다.</p>
        )}
      </section>

      <footer className="border-t border-hairline pt-4 text-xs text-ink-muted">
        <p>
          공고 #{posting.id} · 버전 {posting.postingVersion} · 최근 갱신{" "}
          {formatDateTime(posting.updatedAt)}
        </p>
        <p className="mt-1">
          버전은 수집 파이프라인이 변경을 감지할 때마다 증가하며, 낮은 버전의 이벤트는 최신 상태를
          덮어쓰지 않습니다.
        </p>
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
