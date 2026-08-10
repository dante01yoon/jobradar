"use client";

import { useActionState } from "react";

import { Field, FormMessage, SubmitButton } from "@/components/admin/form";
import { loginAction } from "@/app/admin/actions";
import { IDLE_ACTION } from "@/lib/admin/action-state";

export function LoginForm({ next }: { next: string }) {
  const [state, formAction] = useActionState(loginAction, IDLE_ACTION);

  return (
    <form action={formAction} className="jr-card flex flex-col gap-4 p-5">
      <input type="hidden" name="next" value={next} />

      <Field id="login-email" label="이메일">
        <input
          id="login-email"
          name="email"
          type="email"
          autoComplete="username"
          required
          className="jr-field"
        />
      </Field>

      <Field id="login-password" label="비밀번호">
        <input
          id="login-password"
          name="password"
          type="password"
          autoComplete="current-password"
          required
          className="jr-field"
        />
      </Field>

      <SubmitButton pendingLabel="확인 중…">로그인</SubmitButton>
      <FormMessage state={state} />
    </form>
  );
}
