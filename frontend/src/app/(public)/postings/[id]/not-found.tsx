import Link from "next/link";

export default function PostingNotFound() {
  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center gap-2 px-4 py-20 text-center">
      <p className="text-sm font-medium text-ink">공고를 찾을 수 없습니다</p>
      <p className="text-sm text-ink-muted">
        삭제되었거나 아직 수집되지 않은 공고일 수 있습니다.
      </p>
      <Link
        href="/"
        className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
      >
        공고 검색으로
      </Link>
    </div>
  );
}
