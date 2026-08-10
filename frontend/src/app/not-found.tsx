import Link from "next/link";

export default function NotFound() {
  return (
    <div className="mx-auto flex max-w-3xl flex-col items-center gap-2 px-4 py-20 text-center">
      <p className="text-sm font-medium text-ink">페이지를 찾을 수 없습니다</p>
      <p className="text-sm text-ink-muted">주소가 바뀌었거나 삭제된 화면입니다.</p>
      <Link
        href="/"
        className="mt-3 rounded-lg bg-accent px-4 py-2 text-sm font-medium text-accent-ink transition-colors hover:bg-accent-hover"
      >
        공고 검색으로
      </Link>
    </div>
  );
}
