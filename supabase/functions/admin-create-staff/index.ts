const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const ROLES = new Set(["assistant_manager", "shift_supervisor", "barista"]);
const INPUT_FIELDS = new Set([
  "personnel_code",
  "display_name",
  "role",
  "star_rating",
  "can_baker_open",
  "can_cashier",
  "can_floor",
  "default_target_shifts",
  "personal_off_days_override",
  "delivery",
]);
const PROFILE_FIELDS =
  "id,branch_id,personnel_code,display_name,role,star_rating," +
  "can_baker_open,can_cashier,can_floor,default_target_shifts,active,must_change_password,revision";

class RequestError extends Error {
  constructor(
    readonly status: number,
    readonly code: string,
    readonly field?: string,
  ) {
    super(code);
  }
}

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers":
    "authorization, apikey, content-type, idempotency-key",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(data: unknown, status: number) {
  return Response.json(data, {
    status,
    headers: {
      ...cors,
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
    },
  });
}

function object(value: unknown): Record<string, unknown> {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    throw new RequestError(400, "invalid_body");
  }
  return value as Record<string, unknown>;
}

async function parseBody(request: Request) {
  if (
    request.headers.get("content-type")?.split(";", 1)[0].trim() !==
      "application/json"
  ) {
    throw new RequestError(400, "expected_json");
  }
  const reader = request.body?.getReader();
  if (!reader) throw new RequestError(400, "invalid_body");
  const buffer = new Uint8Array(4096);
  let length = 0;
  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      if (length + value.length > buffer.length) {
        await reader.cancel();
        throw new RequestError(413, "body_too_large");
      }
      buffer.set(value, length);
      length += value.length;
    }
    return object(
      JSON.parse(
        new TextDecoder("utf-8", { fatal: true }).decode(
          buffer.subarray(0, length),
        ),
      ),
    );
  } catch (error) {
    if (error instanceof RequestError) throw error;
    throw new RequestError(400, "invalid_body");
  } finally {
    reader.releaseLock();
  }
}

function normalizeCode(raw: string) {
  return raw.trim().replace(
    /[۰-۹٠-٩]/g,
    (digit) => String(digit.charCodeAt(0) & 15),
  )
    .replace(/[a-z]/g, (letter) => letter.toUpperCase());
}

function validate(body: Record<string, unknown>) {
  if (Object.keys(body).some((key) => !INPUT_FIELDS.has(key))) {
    throw new RequestError(400, "unexpected_field");
  }
  const personnelCode = typeof body.personnel_code === "string"
    ? normalizeCode(body.personnel_code)
    : "";
  if (!/^VLN[A-Z0-9]{1,29}$/.test(personnelCode)) {
    throw new RequestError(400, "invalid_field", "personnel_code");
  }
  const name = typeof body.display_name === "string"
    ? body.display_name.trim()
    : "";
  if (!name || [...name].length > 120 || /[\u0000-\u001f\u007f]/.test(name)) {
    throw new RequestError(400, "invalid_field", "display_name");
  }
  const role = body.role;
  if (typeof role !== "string" || !ROLES.has(role)) {
    throw new RequestError(400, "invalid_field", "role");
  }
  const stars = body.star_rating;
  if (
    typeof stars !== "number" || !Number.isInteger(stars) || stars < 1 ||
    stars > 5 ||
    (role !== "barista" && stars !== 5)
  ) {
    throw new RequestError(400, "invalid_field", "star_rating");
  }
  const fixedCap = role === "assistant_manager";
  const target = Object.hasOwn(body, "default_target_shifts")
    ? body.default_target_shifts
    : fixedCap
    ? 4
    : 5;
  if (
    typeof target !== "number" || !Number.isInteger(target) || target < 4 ||
    target > 6 ||
    (fixedCap && target !== 4)
  ) {
    throw new RequestError(400, "invalid_field", "default_target_shifts");
  }
  if (
    body.personal_off_days_override != null &&
    (typeof body.personal_off_days_override !== "number" ||
      !Number.isInteger(body.personal_off_days_override) ||
      body.personal_off_days_override < 0 ||
      body.personal_off_days_override > 7 - target)
  ) {
    throw new RequestError(400, "invalid_field", "personal_off_days_override");
  }
  if (
    Object.hasOwn(body, "delivery") && body.delivery !== "temporary_password"
  ) {
    throw new RequestError(400, "invalid_field", "delivery");
  }
  const skill = (field: string, fallback: boolean) => {
    if (!Object.hasOwn(body, field)) return fallback;
    const value = body[field];
    if (typeof value !== "boolean") {
      throw new RequestError(400, "invalid_field", field);
    }
    return value;
  };
  return {
    personnel_code: personnelCode,
    display_name: name,
    role,
    star_rating: stars,
    can_baker_open: skill("can_baker_open", false),
    can_cashier: skill("can_cashier", stars > 1 && !fixedCap),
    can_floor: skill("can_floor", stars > 1 && !fixedCap),
    default_target_shifts: target,
    ...(body.personal_off_days_override == null
      ? {}
      : { personal_off_days_override: body.personal_off_days_override }),
  };
}

function environment(name: string) {
  const value = Deno.env.get(name);
  if (!value) throw new RequestError(503, "provisioning_unavailable");
  return value;
}

function readClaims(token: string): Record<string, unknown> {
  try {
    const encoded = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return object(JSON.parse(atob(encoded)));
  } catch {
    throw new RequestError(401, "invalid_session");
  }
}

function temporaryPassword() {
  const bytes = crypto.getRandomValues(new Uint8Array(24));
  return "Sk7!" +
    btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_");
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") {
    return new Response(null, { headers: cors });
  }
  if (request.method !== "POST") {
    return json({ error: "method_not_allowed" }, 405);
  }
  try {
    const token = request.headers.get("authorization")?.match(
      /^Bearer ([\w-]+\.[\w-]+\.[\w-]+)$/i,
    )?.[1];
    if (!token || token.length > 8192) {
      throw new RequestError(401, "invalid_session");
    }

    const origin = environment("SUPABASE_URL").replace(/\/$/, "");
    const anonKey = environment("SUPABASE_ANON_KEY");
    const serviceKey = environment("SUPABASE_SERVICE_ROLE_KEY");
    const api = (path: string, key: string, bearer: string, body?: unknown) =>
      fetch(origin + path, {
        method: body === undefined ? "GET" : "POST",
        headers: {
          apikey: key,
          Authorization: "Bearer " + bearer,
          "Content-Type": "application/json",
        },
        body: body === undefined ? undefined : JSON.stringify(body),
        redirect: "error",
        signal: AbortSignal.timeout(10_000),
      });

    // Supabase Auth verifies the supplied token and resolves the live user.
    const session = await api("/auth/v1/user", anonKey, token);
    if (!session.ok) {
      if ([400, 401, 403, 404].includes(session.status)) {
        throw new RequestError(401, "invalid_session");
      }
      if (session.status === 429) throw new RequestError(429, "throttled");
      throw new RequestError(503, "provisioning_unavailable");
    }
    const caller = await session.json();
    const claims = readClaims(token);
    const issuer = Deno.env.get("SKAJ_AUTH_ISSUER") ?? origin + "/auth/v1";
    const now = Math.floor(Date.now() / 1000);
    if (
      typeof caller.id !== "string" || !UUID.test(caller.id) ||
      claims.sub !== caller.id ||
      claims.iss !== issuer || claims.aud !== "authenticated" ||
      claims.role !== "authenticated" ||
      typeof claims.iat !== "number" || !Number.isSafeInteger(claims.iat) ||
      claims.iat > now ||
      typeof claims.exp !== "number" || !Number.isSafeInteger(claims.exp) ||
      claims.exp <= now
    ) {
      throw new RequestError(401, "invalid_session");
    }
    const requestId = request.headers.get("idempotency-key");
    if (!requestId || !UUID.test(requestId)) {
      throw new RequestError(400, "invalid_idempotency_key");
    }
    const profile = validate(await parseBody(request));

    const reserve = async () => {
      const response = await api(
        "/rest/v1/rpc/skaj_reserve_staff",
        serviceKey,
        serviceKey,
        {
          p_actor: caller.id,
          p_issued_at: claims.iat,
          p_request: requestId,
          p_profile: profile,
        },
      );
      if (!response.ok) {
        if (response.status === 403) {
          throw new RequestError(403, "insufficient_authority");
        }
        if (response.status === 409) {
          throw new RequestError(409, "conflicting_request");
        }
        if (response.status === 429) throw new RequestError(429, "throttled");
        throw new RequestError(503, "provisioning_unavailable");
      }
      const [reservation] = await response.json();
      if (!reservation?.staff_id) {
        throw new RequestError(503, "provisioning_unavailable");
      }
      return reservation;
    };

    const reservation = await reserve();
    const replay = () =>
      json({
        staff_id: reservation.staff_id,
        delivery: "temporary_password",
        status: "created",
      }, 200);
    if (reservation.linked) return replay();

    const password = temporaryPassword();
    const created = await api("/auth/v1/admin/users", serviceKey, serviceKey, {
      email: profile.personnel_code.toLowerCase() + "@skaj.internal",
      password,
      email_confirm: true,
      app_metadata: { skaj_provision_request: requestId },
    });
    if (!created.ok) {
      if (created.status === 429) throw new RequestError(429, "throttled");
      if ((await reserve()).linked) return replay();
      if ([409, 422].includes(created.status)) {
        const problem = await created.json();
        if (
          ["email_exists", "user_already_exists"].includes(problem.error_code)
        ) {
          throw new RequestError(409, "conflicting_request");
        }
      }
      throw new RequestError(503, "provisioning_unavailable");
    }
    const user = await created.json();
    if (
      typeof user.id !== "string" || !UUID.test(user.id) ||
      !user.email_confirmed_at
    ) {
      throw new RequestError(503, "provisioning_unavailable");
    }

    const query = new URLSearchParams({
      auth_user_id: "eq." + user.id,
      provision_request_id: "eq." + requestId,
      select: PROFILE_FIELDS,
    });
    const load = await api(
      "/rest/v1/staff_profiles?" + query,
      serviceKey,
      serviceKey,
    );
    if (!load.ok) throw new RequestError(503, "provisioning_unavailable");
    const [linked] = await load.json();
    if (
      linked?.id !== reservation.staff_id || linked.active !== true ||
      linked.must_change_password !== true
    ) {
      throw new RequestError(503, "provisioning_unavailable");
    }
    return json({
      staff_id: linked.id,
      profile: linked,
      delivery: "temporary_password",
      must_change_password: true,
      temporary_password: password,
    }, 201);
  } catch (error) {
    if (error instanceof RequestError) {
      return json({
        error: error.code,
        ...(error.field ? { field: error.field } : {}),
      }, error.status);
    }
    // Never log upstream responses or request data.
    console.error("admin-create-staff upstream request failed");
    return json({ error: "provisioning_unavailable" }, 503);
  }
});
