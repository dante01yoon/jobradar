"use client";

import { useActionState } from "react";

import { createCompanyAction } from "@/app/admin/actions";
import { Field, FormMessage, SubmitButton } from "@/components/admin/form";
import { IDLE_ACTION } from "@/lib/admin/action-state";

export function CompanyForm() {
  const [state, formAction] = useActionState(createCompanyAction, IDLE_ACTION);

  return (
    <form
      action={formAction}
      // Clears the input after a successful create so the next entry starts blank.
      key={state.status === "success" ? state.message : "form"}
      className="jr-card flex flex-col gap-3 p-4"
    >
      <div className="flex flex-col gap-3 sm:flex-row sm:items-end">
        <div className="flex-1">
          <Field id="company-name" label="기업 이름" hint="최대 200자. 이름은 중복될 수 없습니다.">
            <input
              id="company-name"
              name="name"
              type="text"
              maxLength={200}
              required
              placeholder="예: Cloudflare"
              className="jr-field"
            />
          </Field>
        </div>
        <SubmitButton pendingLabel="등록 중…">기업 등록</SubmitButton>
      </div>
      <FormMessage state={state} />
    </form>
  );
}
