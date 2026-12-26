const headers = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Cache-Control": "no-store",
};

function reply(status: number) {
  return Response.json({ changed: status === 200 }, { status, headers });
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response(null, { headers });
  if (request.method !== "POST") return reply(405);
  const authorization = request.headers.get("authorization");
  if (!authorization?.match(/^Bearer [\w.-]+$/i)) return reply(401);
  const origin = Deno.env.get("SUPABASE_URL");
  const key = Deno.env.get("SUPABASE_ANON_KEY");
  const admin = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!origin || !key || !admin) return reply(503);

  function call(
    path: string,
    method: string,
    body?: unknown,
    privileged = false,
  ) {
    return fetch(origin + path, {
      method,
      redirect: "error",
      signal: AbortSignal.timeout(10000),
      headers: {
        "Content-Type": "application/json",
        apikey: privileged ? admin! : key!,
        Authorization: privileged ? "Bearer " + admin : authorization!,
      },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  }

  try {
    const session = await call("/auth/v1/user", "GET");
    if (!session.ok) return reply(401);
    const user = await session.json();
    const gate = await call("/rest/v1/rpc/skaj_password_gate", "POST", {});
    if (!gate.ok || (await gate.json())[0]?.must_change_password !== true) {
      return reply(403);
    }
    const profile = await call(
      "/rest/v1/staff_profiles?select=revision&auth_user_id=eq." +
        encodeURIComponent(user.id),
      "GET",
      undefined,
      true,
    );
    if (!profile.ok) return reply(503);
    const [row] = await profile.json();
    if (!row) return reply(403);
    const input = await request.json().catch(() => null);
    if (
      typeof input?.current !== "string" ||
      typeof input.password !== "string" ||
      input.password.length < 8 || input.password.length > 128 ||
      input.current === input.password || input.current.length > 256
    ) return reply(400);
    const proof = await call("/auth/v1/token?grant_type=password", "POST", {
      email: user.email,
      password: input.current,
    });
    if (!proof.ok || (await proof.json()).user?.id !== user.id) {
      return reply(403);
    }
    const updated = await call("/auth/v1/user", "PUT", {
      password: input.password,
      current_password: input.current,
    });
    if (!updated.ok) return reply(updated.status === 422 ? 400 : 503);
    const logout = await call("/auth/v1/logout?scope=global", "POST");
    if (!logout.ok) return reply(503);
    const finish = await call("/rest/v1/rpc/skaj_finish_password", "POST", {
      p_subject: user.id,
      p_revision: row.revision,
    }, true);
    return reply(finish.ok && await finish.json() === true ? 200 : 503);
  } catch {
    return reply(503);
  }
});
