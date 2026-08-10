"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";

import {
  AdminAuthError,
  createCompany,
  createJobSource,
  reindexSearch,
  replayDeadLetter,
  requestCrawl,
} from "@/lib/api/admin";
import { ApiResponseError, ApiUnreachableError } from "@/lib/api/http";
import type { SourceType } from "@/lib/api/types";
import { ensureFreshSession, loginAdmin, logoutAdmin, sanitizeNextPath } from "@/lib/admin/auth";
import { actionError, actionSuccess, type ActionState } from "@/lib/admin/action-state";

const SOURCE_TYPES: SourceType[] = ["FIXTURE", "API", "RSS", "HTML", "BROWSER"];

export async function loginAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const email = text(formData, "email");
  const password = text(formData, "password");
  if (email === "" || password === "") {
    return actionError("이메일과 비밀번호를 입력하세요");
  }

  const result = await loginAdmin(email, password);
  if (!result.ok) {
    return actionError(result.message);
  }
  // Outside the try/catch: redirect() signals by throwing.
  redirect(sanitizeNextPath(text(formData, "next") || null));
}

export async function logoutAction(): Promise<void> {
  await logoutAdmin();
  redirect("/admin/login");
}

export async function createCompanyAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const name = text(formData, "name");
  if (name === "") {
    return actionError("기업 이름을 입력하세요");
  }
  if (name.length > 200) {
    return actionError("기업 이름은 200자를 넘을 수 없습니다");
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError("세션이 만료되었습니다. 다시 로그인하세요.");
  }
  try {
    const company = await createCompany(session, name);
    revalidatePath("/admin/companies");
    revalidatePath("/admin");
    return actionSuccess(`기업 #${company.id} ${company.name} 등록됨`);
  } catch (error) {
    return describe(error);
  }
}

export async function createJobSourceAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const companyId = Number(text(formData, "companyId"));
  if (!Number.isInteger(companyId) || companyId < 1) {
    return actionError("기업을 선택하세요");
  }

  const sourceType = text(formData, "sourceType") as SourceType;
  if (!SOURCE_TYPES.includes(sourceType)) {
    return actionError("출처 유형이 올바르지 않습니다");
  }

  const externalCompanyKey = text(formData, "externalCompanyKey");
  if (externalCompanyKey === "" || externalCompanyKey.length > 200) {
    return actionError("외부 식별자는 1~200자여야 합니다");
  }

  const crawlIntervalSeconds = Number(text(formData, "crawlIntervalSeconds"));
  if (!Number.isInteger(crawlIntervalSeconds) || crawlIntervalSeconds < 1) {
    return actionError("수집 주기는 1초 이상의 정수여야 합니다");
  }

  // Parsed here so a typo returns a form error instead of a backend 400.
  let configuration: Record<string, unknown>;
  try {
    const parsed: unknown = JSON.parse(text(formData, "configuration") || "{}");
    if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
      return actionError("configuration은 JSON 객체여야 합니다");
    }
    configuration = parsed as Record<string, unknown>;
  } catch {
    return actionError("configuration JSON을 해석할 수 없습니다");
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError("세션이 만료되었습니다. 다시 로그인하세요.");
  }
  try {
    const source = await createJobSource(session, {
      companyId,
      sourceType,
      externalCompanyKey,
      configuration,
      crawlIntervalSeconds,
    });
    revalidatePath("/admin/job-sources");
    revalidatePath("/admin");
    return actionSuccess(`출처 #${source.id} (${source.sourceType}) 등록됨`);
  } catch (error) {
    return describe(error);
  }
}

export async function requestCrawlAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const sourceId = Number(text(formData, "sourceId"));
  if (!Number.isInteger(sourceId) || sourceId < 1) {
    return actionError("출처 ID가 올바르지 않습니다");
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError("세션이 만료되었습니다. 다시 로그인하세요.");
  }
  try {
    const run = await requestCrawl(session, sourceId);
    revalidatePath("/admin/crawl-runs");
    revalidatePath("/admin/job-sources");
    revalidatePath("/admin");
    return actionSuccess(
      `수집 요청됨 · run #${run.id}, generation ${run.generation}. 결과는 수집 이력에서 확인하세요.`,
    );
  } catch (error) {
    return describe(error);
  }
}

export async function replayDeadLetterAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const id = Number(text(formData, "id"));
  if (!Number.isInteger(id) || id < 1) {
    return actionError("DLQ 항목 ID가 올바르지 않습니다");
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError("세션이 만료되었습니다. 다시 로그인하세요.");
  }
  try {
    const event = await replayDeadLetter(session, id);
    revalidatePath("/admin/dead-letters");
    revalidatePath("/admin");
    return actionSuccess(`#${event.id} 재처리 완료 (${event.originalTopic})`);
  } catch (error) {
    return describe(error);
  }
}

export async function reindexAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  // Typed confirmation: the swap rebuilds the whole index and cannot be undone
  // by a button, so it must not be a single misclick.
  if (text(formData, "confirm") !== "REINDEX") {
    return actionError("확인란에 REINDEX를 정확히 입력하세요");
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError("세션이 만료되었습니다. 다시 로그인하세요.");
  }
  try {
    const result = await reindexSearch(session);
    revalidatePath("/admin/search");
    return actionSuccess(
      `재색인 완료 · 대상 인덱스 ${result.targetIndex}, 색인된 공고 ${result.indexedPostings.toLocaleString("ko-KR")}건`,
    );
  } catch (error) {
    return describe(error);
  }
}

function text(formData: FormData, key: string): string {
  const value = formData.get(key);
  return typeof value === "string" ? value.trim() : "";
}

function describe(error: unknown): ActionState {
  if (error instanceof AdminAuthError) {
    return actionError(`${error.message} (HTTP ${error.status})`);
  }
  if (error instanceof ApiUnreachableError) {
    return actionError(error.message);
  }
  if (error instanceof ApiResponseError) {
    return actionError(`${error.message} (${error.code}, correlation ${error.correlationId})`);
  }
  return actionError(error instanceof Error ? error.message : "알 수 없는 오류가 발생했습니다");
}
