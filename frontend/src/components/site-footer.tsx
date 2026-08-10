export function SiteFooter() {
  return (
    <footer className="border-t border-hairline">
      <div className="mx-auto max-w-6xl px-4 py-6 text-xs leading-relaxed text-ink-muted">
        <p>
          JobRadar는 기업 공식 채용 출처만 수집합니다. 공고 원문과 지원 절차는 각 기업의 채용
          페이지를 따릅니다.
        </p>
        <p className="mt-1">
          검색은 Elasticsearch, 통계는 MySQL 집계를 사용하며 수집 주기에 따라 최신 상태와 차이가 날
          수 있습니다.
        </p>
      </div>
    </footer>
  );
}
