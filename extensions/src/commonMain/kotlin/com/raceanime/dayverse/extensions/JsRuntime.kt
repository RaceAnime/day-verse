package com.raceanime.dayverse.extensions

import com.raceanime.dayverse.core.net.HttpGateway
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.Jsoup
import org.mozilla.javascript.Context
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

data class JsRunResult(
    val ok: Boolean,
    val value: String = "",
    val error: String? = null
)

/**
 * Embedded Mozilla Rhino JS Engine (runs identically on Android ART & Desktop x64).
 *
 * Upgraded v2.0 shims for real LNReader v2/v3 plugins:
 *  - `fetchApi(url, init)` / `fetch(url, init)` / `fetchText(url)` backed by real `HttpGateway`
 *  - Real Jsoup-backed `cheerio.load(html)` (`$`, `.find()`, `.text()`, `.html()`, `.attr()`,
 *    `.each()`, `.map()`, `.first()`, `.last()`, `.eq()`, `.remove()`, `.length`)
 *  - `require()` shims for `cheerio`, `htmlparser2`, `@libs/fetch`, `@libs/novelStatus`,
 *    `@libs/filterInputs`, `@libs/defaultCover`, `dayjs`, `urlencode`
 *  - Universal CommonJS / ESM / class / Promise unwrapper (Rhino ES6)
 */
class EmbeddedJsRuntime(private val http: HttpGateway) {

    class HostBridge(private val http: HttpGateway) {
        private val store = mutableMapOf<String, String>()
        val logs = mutableListOf<String>()
        private val json = Json { ignoreUnknownKeys = true }

        fun httpGet(url: String): String = runBlocking { http.getText(url).body }
        fun httpGetStatus(url: String): String = runBlocking {
            val r = http.getText(url)
            JsonObject(
                mapOf(
                    "ok" to JsonPrimitive(r.ok),
                    "status" to JsonPrimitive(r.status),
                    "body" to JsonPrimitive(r.body)
                )
            ).toString()
        }
        fun httpPost(url: String, body: String): String = runBlocking {
            val r = http.postJson(url, body)
            JsonObject(
                mapOf(
                    "ok" to JsonPrimitive(r.ok),
                    "status" to JsonPrimitive(r.status),
                    "body" to JsonPrimitive(r.body)
                )
            ).toString()
        }
        fun storageGet(k: String): String = store[k].orEmpty()
        fun storageSet(k: String, v: String) { store[k] = v }
        fun log(msg: String) { logs.add(msg) }

        // Real Jsoup selector helpers invoked by JS cheerio shim
        fun jsoupSelectCount(html: String, css: String): Int = runCatching {
            Jsoup.parse(html).select(css).size
        }.getOrDefault(0)

        fun jsoupSelectHtmlList(html: String, css: String): String = runCatching {
            val els = Jsoup.parse(html).select(css)
            JsonArray(els.map { JsonPrimitive(it.outerHtml()) }).toString()
        }.getOrDefault("[]")

        fun jsoupText(html: String, css: String): String = runCatching {
            val doc = Jsoup.parse(html)
            if (css.isBlank()) doc.text() else doc.select(css).text()
        }.getOrDefault("")

        fun jsoupInnerHtml(html: String, css: String): String = runCatching {
            val doc = Jsoup.parse(html)
            if (css.isBlank()) doc.body().html() else (doc.selectFirst(css)?.html().orEmpty())
        }.getOrDefault("")

        fun jsoupAttr(html: String, css: String, attr: String): String = runCatching {
            val doc = Jsoup.parse(html)
            val el = if (css.isBlank()) doc.body().children().firstOrNull() else doc.selectFirst(css)
            el?.attr(attr).orEmpty()
        }.getOrDefault("")

        fun jsoupRemove(html: String, css: String): String = runCatching {
            val doc = Jsoup.parseBodyFragment(html)
            doc.select(css).remove()
            doc.body().html()
        }.getOrDefault(html)

        fun htmlToPlainParagraphs(html: String): String = runCatching {
            val doc = Jsoup.parseBodyFragment(html)
            doc.select("script, style, noscript").remove()
            doc.select("br").append("\n")
            doc.select("p, div, h1, h2, h3, h4, li").prepend("\n\n")
            doc.text().replace(Regex("[ \t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()
        }.getOrDefault(html)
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
        var fetchApi = function(url, init) {
            var raw;
            if (init && init.method && String(init.method).toUpperCase() === 'POST') {
                raw = JSON.parse(String(__host.httpPost(String(url), String(init.body || ''))));
            } else {
                raw = JSON.parse(String(__host.httpGetStatus(String(url))));
            }
            return {
                ok: raw.ok,
                status: raw.status,
                text: function() { return raw.body; },
                json: function() { return JSON.parse(raw.body); }
            };
        };
        var fetch = fetchApi;
        var fetchText = function(url) { return String(__host.httpGet(String(url))); };

        function __wrapCheerioNodes(nodes) {
            var list = nodes || [];
            var obj = {
                length: list.length,
                text: function() {
                    if (!list.length) return '';
                    return list.map(function(h) { return String(__host.jsoupText(h, '')); }).join(' ').trim();
                },
                html: function() {
                    if (!list.length) return '';
                    return String(__host.jsoupInnerHtml(list[0], ''));
                },
                attr: function(name) {
                    if (!list.length) return '';
                    return String(__host.jsoupAttr(list[0], '', String(name)));
                },
                find: function(sel) {
                    var out = [];
                    list.forEach(function(h) {
                        var sub = JSON.parse(String(__host.jsoupSelectHtmlList(h, String(sel))));
                        out = out.concat(sub);
                    });
                    return __wrapCheerioNodes(out);
                },
                first: function() { return __wrapCheerioNodes(list.length ? [list[0]] : []); },
                last: function() { return __wrapCheerioNodes(list.length ? [list[list.length - 1]] : []); },
                eq: function(i) { return __wrapCheerioNodes(i >= 0 && i < list.length ? [list[i]] : []); },
                remove: function(sel) {
                    if (sel) {
                        list = list.map(function(h) { return String(__host.jsoupRemove(h, String(sel))); });
                    }
                    return obj;
                },
                each: function(fn) {
                    for (var i = 0; i < list.length; i++) {
                        fn.call(list[i], i, list[i]);
                    }
                    return obj;
                },
                map: function(fn) {
                    var res = [];
                    for (var i = 0; i < list.length; i++) {
                        res.push(fn.call(list[i], i, list[i]));
                    }
                    return {
                        get: function() { return res; },
                        toArray: function() { return res; }
                    };
                },
                toArray: function() { return list; }
            };
            return obj;
        }

        var cheerio = {
            load: function(html) {
                var src = String(html || '');
                var query = function(sel) {
                    if (typeof sel === 'string') {
                        var items = JSON.parse(String(__host.jsoupSelectHtmlList(src, sel)));
                        return __wrapCheerioNodes(items);
                    }
                    if (sel && sel.length !== undefined) return sel;
                    return __wrapCheerioNodes([String(sel || '')]);
                };
                query.html = function() { return src; };
                return query;
            }
        };

        var NovelStatus = {
            Unknown: 'Unknown',
            Ongoing: 'Ongoing',
            Completed: 'Completed',
            Licensed: 'Licensed',
            PublishingFinished: 'PublishingFinished',
            Cancelled: 'Cancelled',
            OnHiatus: 'OnHiatus'
        };

        var require = function(modName) {
            var m = String(modName || '');
            if (m.indexOf('cheerio') !== -1) return { load: cheerio.load, default: cheerio };
            if (m.indexOf('fetch') !== -1) return { fetchApi: fetchApi, fetchText: fetchText };
            if (m.indexOf('novelStatus') !== -1) return { NovelStatus: NovelStatus };
            if (m.indexOf('dayjs') !== -1) return dayjs;
            if (m.indexOf('urlencode') !== -1) return urlencode;
            if (m.indexOf('defaultCover') !== -1) return { defaultCover: '' };
            if (m.indexOf('filterInputs') !== -1) return { FilterTypes: {} };
            return {};
        };

        function __unwrapPlugin(mod) {
            var cur = mod;
            if (cur && cur.default && typeof cur.default === 'object') cur = cur.default;
            if (cur && cur.default && typeof cur.default === 'function') {
                try { cur = new cur.default(); } catch (e) { try { cur = cur.default(); } catch (e2) {} }
            }
            if (typeof cur === 'function') {
                try { cur = new cur(); } catch (e) { try { cur = cur(); } catch (e2) {} }
            }
            if (!cur || (typeof cur.popularNovels !== 'function' && typeof cur.parseNovel !== 'function' && typeof cur.parseChapter !== 'function')) {
                if (typeof exports === 'object' && exports) {
                    if (exports.default) cur = exports.default;
                    else cur = exports;
                }
            }
            return cur;
        }
    """.trimIndent()

    fun invokePluginMethod(pluginSource: String, methodName: String, args: List<String> = emptyList()): JsRunResult {
        val cx = Context.enter()
        return try {
            cx.optimizationLevel = -1 // Interpreted mode — required on Android ART
            cx.languageVersion = Context.VERSION_ES6
            val scope: Scriptable = cx.initStandardObjects()
            val bridge = HostBridge(http)
            ScriptableObject.putProperty(scope, "__host", Context.javaToJS(bridge, scope))

            cx.evaluateString(scope, bootstrapScript(), "dayverse_shims.js", 1, null)

            // Strip simple ESM imports/exports and async/await for Rhino ES6 sync execution
            val normalized = pluginSource
                .replace(Regex("""^\s*import\s+[^;]+;\s*$""", RegexOption.MULTILINE), "")
                .replace(Regex("""\bexport\s+default\s+"""), "module.exports = ")
                .replace(Regex("""\bexport\s+(const|let|var|function|class)\s+"""), "$1 ")
                .replace(Regex("""\basync\s+function\b"""), "function")
                .replace(Regex("""\bawait\s+"""), "")

            cx.evaluateString(scope, normalized, "plugin.js", 1, null)
            val argsJson = args.joinToString(",") { JsonPrimitive(it).toString() }
            val callJs = """
                (function() {
                    var plugin = __unwrapPlugin(module.exports);
                    if (!plugin || typeof plugin['$methodName'] !== 'function') {
                        throw new Error('Plugin does not export method $methodName');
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

    fun htmlToReadableText(html: String): String = runCatching {
        val doc = Jsoup.parseBodyFragment(html)
        doc.select("script, style, noscript").remove()
        doc.select("br").append("\n")
        doc.select("p, div, h1, h2, h3, h4, li").prepend("\n\n")
        doc.text().replace(Regex("[ \t]+"), " ").replace(Regex("\n{3,}"), "\n\n").trim()
    }.getOrDefault(html)

    /** Self-test verifying CommonJS/ESM + real Jsoup cheerio shim. */
    fun verifyExportUnwrap(): JsRunResult {
        val sample = """
            export default {
                id: 'selftest',
                name: 'SelfTest',
                popularNovels: function() {
                    var $ = cheerio.load('<div class="item"><a href="/n1">Test Novel</a></div>');
                    return [{ name: $('.item a').text(), path: $('.item a').attr('href') }];
                },
                parseNovel: function(p) { return { name: 'Test Novel', chapters: [{ name: 'Ch 1', path: '/c1' }] }; },
                parseChapter: function(p) { return '<p>Verified Jsoup + Rhino Content</p>'; }
            };
        """.trimIndent()
        return invokePluginMethod(sample, "popularNovels", emptyList())
    }
}
