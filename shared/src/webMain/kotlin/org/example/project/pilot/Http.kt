package org.example.project.pilot

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private fun startFetch(
    url: String, method: String, key: String, token: String?, body: String?, requestId: String?,
    done: (Int, String) -> Unit,
): () -> Unit = js("""
    (() => {
        const controller = new AbortController();
        const headers = {apikey: key, 'Content-Type': 'application/json'};
        if (token) headers.Authorization = 'Bearer ' + token;
        if (requestId) headers['Idempotency-Key'] = requestId;
        fetch(url, {method, headers, body, signal: controller.signal, credentials: 'omit',
            cache: 'no-store', redirect: 'error'}).then(response => {
            if (!response.ok || !response.body) {
                done(response.status, '');
                return;
            }
            const reader = response.body.getReader();
            const decoder = new TextDecoder();
            let text = '', size = 0;
            function consume(part) {
                if (part.done) return done(response.status, text + decoder.decode());
                size += part.value.length;
                if (size > 4194304) {
                    controller.abort();
                    throw new Error('Response too large');
                }
                text += decoder.decode(part.value, {stream:true});
                return reader.read().then(consume);
            }
            return reader.read().then(consume);
        }).catch(() => done(0, ''));
        return () => controller.abort();
    })()
""")

internal actual val pilotTransport = Transport { path, method, token, body, requestId ->
    suspendCancellableCoroutine { continuation ->
        val abort = startFetch(pilotOrigin + path, method, pilotKey, token, body, requestId) { status, text ->
            if (continuation.isActive) continuation.resume(HttpResult(status, text))
        }
        continuation.invokeOnCancellation { abort() }
    }
}
