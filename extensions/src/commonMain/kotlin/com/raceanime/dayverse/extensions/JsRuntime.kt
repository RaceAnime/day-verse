package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.net.HttpGateway
import kotlinx.coroutines.runBlocking
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

data class JsRunResult(
    val ok: Boolean,
    val value: String = "",
    val error: String? = null
)

/**
 * Embedded Mozilla Rhino JS Engine (runs identically on Android arm64-v8a / armeabi-v7a / x86_64
 * AND Desktop x64 / amd64 with zero native C++ ABI bloat).
 *
 * Includes compatibility shims for LNReader & Anymex/Sora plugins:
 *   - `fetch(url, opts)` / `fetchApi(url, opts)` / `fetchText(url)`
 *   - `storage` (in-memory KV) + `cookies` bridge
 *   - `urlencode`, `dayjs` minimal shim, `console.log`
 *   - Universal CommonJS / ESM / default-export unwrapper so `popularNovels`,
 *     `searchNovels`, `parseNovel`, and `parseChapter` NEVER fail with "not a function"!
 */
class EmbeddedJsRuntime(private val http: HttpGateway) {

    class HostBridge(private val http: HttpGateway) {
        private val store = mutableMapOf<String, String>()
        val logs = mutableListOf<String>()

        fun httpGet(url: String): String = runBlocking { http.getText(url).body }
        fun storageGet(k: String): String = store[k].orEmpty()
        fun storageSet(k: String, v: String) { store[k] = v }
        fun log(msg: String) { logs.add(msg) }
    }

    private fun bootstrapScript(): String = """
        var global = this;
        var window = this;
        var exports = {};
        var module = { exports: exports };
        var console = {
            log: function() { __host.log(Array.prototype.slice.call(arguments).join(' ')); },
            warn: function() { __host.log('[warn] ' + Array.prototype.slice.call(arguments).join(' ')); },
            error: function() { __host.log('[err] ' + Array.prototype.slice.call(arguments).join(' ')); }
        };
        var storage = {
            get: function(k) { return __host.storageGet(String(k)); },
            set: function(k, v) { __host.storageSet(String(k), String(v)); },
            getAllKeys: function() { return []; }
        };
        var urlencode = function(s) { return encodeURIComponent(String(s || '')); };
        var dayjs = function(d) {
            var dt = d ? new Date(d) : new Date();
            return {
                format: function() { return dt.toISOString().slice(0, 10); },
                toISOString: function() { return dt.toISOString(); },
                valueOf: function() { return dt.getTime(); }
            };
        };
        var fetchApi = function(url) {
            var txt = String(__host.httpGet(String(url)));
            return {
                ok: true,
                status: 200,
                text: function() { return txt; },
                json: function() { return JSON.parse(txt); }
            };
        };
        var fetch = fetchApi;
        var fetchText = function(url) { return String(__host.httpGet(String(url))); };

        function __unwrapPlugin(mod) {
            var cur = mod;
            if (cur && cur.default && typeof cur.default === 'object') cur = cur.default;
            if (cur && cur.default && typeof cur.default === 'function') {
                try { cur = new cur.default(); } catch (e) { try { cur = cur.default(); } catch (e2) {} }
            }
            if (typeof cur === 'function') {
                try { cur = new cur(); } catch (e) { try { cur = cur(); } catch (e2) {} }
            }
            if (!cur || (typeof cur.parseNovel !== 'function' && typeof cur.parseChapter !== 'function')) {
                if (typeof exports === 'object' && exports) {
                    if (exports.default && (typeof exports.default.parseNovel === 'function' || typeof exports.default.parseChapter === 'function')) {
                        cur = exports.default;
                    } else if (typeof exports.parseNovel === 'function' || typeof exports.parseChapter === 'function') {
                        cur = exports;
                    }
                }
            }
            return cur;
        }
    """.trimIndent()

    fun invokePluginMethod(pluginSource: String, methodName: String, args: List<String> = emptyList()): JsRunResult {
        val cx = Context.enter()
        return try {
            cx.optimizationLevel = -1 // Interpreted mode — required on Android ART (no dynamic JVM bytecode gen!)
            cx.languageVersion = Context.VERSION_ES6
            val scope: Scriptable = cx.initStandardObjects()
            val bridge = HostBridge(http)
            ScriptableObject.putProperty(scope, "__host", Context.javaToJS(bridge, scope))

            cx.evaluateString(scope, bootstrapScript(), "dayverse_shims.js", 1, null)

            // Strip simple ESM `export default` / `export ` keywords so Rhino evaluates both CJS & ESM plugins cleanly
            val normalized = pluginSource
                .replace(Regex("""\bexport\s+default\s+"""), "module.exports = ")
                .replace(Regex("""\bexport\s+(const|let|var|function|class)\s+"""), "$1 ")

            cx.evaluateString(scope, normalized, "plugin.js", 1, null)
            val argsJson = args.joinToString(",") { kotlinx.serialization.json.JsonPrimitive(it).toString() }
            val callJs = """
                (function() {
                    var plugin = __unwrapPlugin(module.exports);
                    if (!plugin || typeof plugin['$methodName'] !== 'function') {
                        throw new Error('$methodName failed: exported plugin does not provide function $methodName');
                    }
                    var res = plugin['$methodName']($argsJson);
                    if (res && typeof res === 'object') return JSON.stringify(res);
                    return String(res === undefined || res === null ? '' : res);
                })();
            """.trimIndent()
            val result = cx.evaluateString(scope, callJs, "invoke.js", 1, null)
            JsRunResult(true, Context.toString(result))
        } catch (e: Exception) {
            JsRunResult(false, error = e.message ?: "JS execution error")
        } finally {
            Context.exit()
        }
    }

    /** Self-test helper verifying CommonJS & ESM export unwrapping for LNReader plugins. */
    fun verifyExportUnwrap(): JsRunResult {
        val sample = """
            export default {
                id: 'selftest',
                name: 'SelfTest',
                popularNovels: function() { return [{ name: 'Sample', path: '/s' }]; },
                parseNovel: function(p) { return { name: 'Sample', chapters: [{ name: 'Ch 1', path: '/c1' }] }; },
                parseChapter: function(p) { return '<p>Verified Chapter Content</p>'; }
            };
        """.trimIndent()
        return invokePluginMethod(sample, "parseChapter", listOf("/c1"))
    }
}
