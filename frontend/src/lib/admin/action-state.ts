export type ActionState = {
  status: "idle" | "success" | "error";
  message: string;
};

export const IDLE_ACTION: ActionState = { status: "idle", message: "" };

export function actionError(message: string): ActionState {
  return { status: "error", message };
}

export function actionSuccess(message: string): ActionState {
  return { status: "success", message };
}
