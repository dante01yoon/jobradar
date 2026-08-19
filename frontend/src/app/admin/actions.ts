"use server";

import { revalidatePath } from "next/cache";
import { redirect } from "next/navigation";
import { getTranslations } from "next-intl/server";

import {
  AdminAuthError,
  createCompany,
  createJobSource,
  reindexSearch,
  replayDeadLetter,
  requestCrawl,
} from "@/lib/api/admin";
import { API_BASE_URL, ApiResponseError, ApiUnreachableError } from "@/lib/api/http";
import type { SourceType } from "@/lib/api/types";
import {
  ensureFreshSession,
  loginAdmin,
  logoutAdmin,
  sanitizeNextPath,
  type AuthFailure,
} from "@/lib/admin/auth";
import { actionError, actionSuccess, type ActionState } from "@/lib/admin/action-state";

const SOURCE_TYPES: SourceType[] = ["FIXTURE", "API", "RSS", "HTML", "BROWSER"];

export async function loginAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  const email = text(formData, "email");
  const password = text(formData, "password");
  if (email === "" || password === "") {
    return actionError(t("credentialsRequired"));
  }

  const result = await loginAdmin(email, password);
  if (!result.ok) {
    return actionError(await describeAuthFailure(result));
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
  const t = await getTranslations("Admin.Actions");
  const name = text(formData, "name");
  if (name === "") {
    return actionError(t("companyNameRequired"));
  }
  if (name.length > 200) {
    return actionError(t("companyNameTooLong"));
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError(t("sessionExpired"));
  }
  try {
    const company = await createCompany(session, name);
    revalidatePath("/admin/companies");
    revalidatePath("/admin");
    return actionSuccess(t("companyCreated", { id: company.id, name: company.name }));
  } catch (error) {
    return describe(error);
  }
}

export async function createJobSourceAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  const companyId = Number(text(formData, "companyId"));
  if (!Number.isInteger(companyId) || companyId < 1) {
    return actionError(t("companyRequired"));
  }

  const sourceType = text(formData, "sourceType") as SourceType;
  if (!SOURCE_TYPES.includes(sourceType)) {
    return actionError(t("invalidSourceType"));
  }

  const externalCompanyKey = text(formData, "externalCompanyKey");
  if (externalCompanyKey === "" || externalCompanyKey.length > 200) {
    return actionError(t("invalidExternalKey"));
  }

  const crawlIntervalSeconds = Number(text(formData, "crawlIntervalSeconds"));
  if (!Number.isInteger(crawlIntervalSeconds) || crawlIntervalSeconds < 1) {
    return actionError(t("invalidInterval"));
  }

  // Parsed here so a typo returns a form error instead of a backend 400.
  let configuration: Record<string, unknown>;
  try {
    const parsed: unknown = JSON.parse(text(formData, "configuration") || "{}");
    if (parsed === null || typeof parsed !== "object" || Array.isArray(parsed)) {
      return actionError(t("configurationNotObject"));
    }
    configuration = parsed as Record<string, unknown>;
  } catch {
    return actionError(t("configurationNotJson"));
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError(t("sessionExpired"));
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
    return actionSuccess(t("sourceCreated", { id: source.id, type: source.sourceType }));
  } catch (error) {
    return describe(error);
  }
}

export async function requestCrawlAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  const sourceId = Number(text(formData, "sourceId"));
  if (!Number.isInteger(sourceId) || sourceId < 1) {
    return actionError(t("invalidSourceId"));
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError(t("sessionExpired"));
  }
  try {
    const run = await requestCrawl(session, sourceId);
    revalidatePath("/admin/crawl-runs");
    revalidatePath("/admin/job-sources");
    revalidatePath("/admin");
    return actionSuccess(t("crawlRequested", { id: run.id, generation: run.generation }));
  } catch (error) {
    return describe(error);
  }
}

export async function replayDeadLetterAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  const id = Number(text(formData, "id"));
  if (!Number.isInteger(id) || id < 1) {
    return actionError(t("invalidDeadLetterId"));
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError(t("sessionExpired"));
  }
  try {
    const event = await replayDeadLetter(session, id);
    revalidatePath("/admin/dead-letters");
    revalidatePath("/admin");
    return actionSuccess(t("deadLetterReplayed", { id: event.id, topic: event.originalTopic }));
  } catch (error) {
    return describe(error);
  }
}

export async function reindexAction(
  _previous: ActionState,
  formData: FormData,
): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  // Typed confirmation: the swap rebuilds the whole index and cannot be undone
  // by a button, so it must not be a single misclick.
  if (text(formData, "confirm") !== "REINDEX") {
    return actionError(t("confirmReindex"));
  }

  const session = await ensureFreshSession();
  if (session === null) {
    return actionError(t("sessionExpired"));
  }
  try {
    const result = await reindexSearch(session);
    revalidatePath("/admin/search");
    return actionSuccess(
      t("reindexed", { index: result.targetIndex, count: result.indexedPostings }),
    );
  } catch (error) {
    return describe(error);
  }
}

function text(formData: FormData, key: string): string {
  const value = formData.get(key);
  return typeof value === "string" ? value.trim() : "";
}

async function describeAuthFailure(failure: AuthFailure): Promise<string> {
  if (failure.reason === "requestFailed") {
    return failure.message;
  }
  if (failure.reason === "unreachable") {
    const errors = await getTranslations("Errors");
    return errors("unreachableMessage", { baseUrl: API_BASE_URL });
  }
  const t = await getTranslations("Admin.Actions");
  return failure.reason === "requestNotSent" ? t("loginFailed") : t(failure.reason);
}

async function describe(error: unknown): Promise<ActionState> {
  const t = await getTranslations("Admin.Actions");
  if (error instanceof AdminAuthError) {
    const errors = await getTranslations("Errors");
    const message =
      error.status === 403 ? errors("forbiddenTitle") : errors("sessionExpiredTitle");
    return actionError(t("authError", { message, status: error.status }));
  }
  if (error instanceof ApiUnreachableError) {
    const errors = await getTranslations("Errors");
    return actionError(errors("unreachableMessage", { baseUrl: API_BASE_URL }));
  }
  if (error instanceof ApiResponseError) {
    const errors = await getTranslations("Errors");
    return actionError(
      t("responseError", {
        message: error.message.trim() === "" ? errors("requestFailedFallback") : error.message,
        code: error.code,
        correlationId: error.correlationId ?? "—",
      }),
    );
  }
  return actionError(error instanceof Error ? error.message : t("unknownError"));
}
