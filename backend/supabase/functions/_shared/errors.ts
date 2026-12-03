export type ErrorCode =
  | "INVALID_PAYLOAD"
  | "UNAUTHORIZED"
  | "REFERENCE_RECORD_NOT_FOUND"
  | "OUT_OF_TABLE_BOUNDS"
  | "PHYSICAL_CONSTRAINT_VIOLATION";

export const CORS_HEADERS: Record<string, string> = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
};

export interface BoundsPayload {
  min: number;
  max: number;
  unit: string;
}

export class EngiCalcHttpError extends Error {
  readonly status: number;
  readonly errorCode: ErrorCode;
  readonly bounds?: BoundsPayload;

  constructor(
    status: number,
    errorCode: ErrorCode,
    message: string,
    bounds?: BoundsPayload,
  ) {
    super(message);
    this.name = "EngiCalcHttpError";
    this.status = status;
    this.errorCode = errorCode;
    this.bounds = bounds;
  }
}

export function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      ...CORS_HEADERS,
      "Content-Type": "application/json; charset=utf-8",
    },
  });
}

export function errorResponse(err: EngiCalcHttpError): Response {
  const payload: Record<string, unknown> = {
    status: "error",
    error_code: err.errorCode,
    message: err.message,
  };
  if (err.bounds) {
    payload.bounds = err.bounds;
  }
  return jsonResponse(payload, err.status);
}
