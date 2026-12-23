# ph-web

<!-- ph-badge-start -->
[![Sonatype Central](https://maven-badges.sml.io/sonatype-central/com.helger.web/ph-web-parent-pom/badge.svg)](https://maven-badges.sml.io/sonatype-central/com.helger.web/ph-web-parent-pom/)
[![javadoc](https://javadoc.io/badge2/com.helger.web/ph-dns/javadoc.svg)](https://javadoc.io/doc/com.helger.web/ph-dns)

> If this project saved you some time or made your day a little easier, a star would mean a lot — it helps others find it too.
<!-- ph-badge-end -->

Java library with common web stuff. It contains the following sub-projects:
* ph-dns (since v9.2.1)
    * DNS client side helper methods based on dnsjava 
* ph-network
    * Contains general network related stuff like Authenticators, network interface, port and proxy classes
* ph-useragent
    * Contains User-Agent/Browser related helpers 
* ph-servlet
    * Contains special jakarta.servlet related helpers 
* ph-mail
    * Contains Jakarta Mail related helpers
* ph-smtp
    * Contains helper classes for asynchronous mail (re-)sending
* ph-httpclient
    * Contains Apache HTTP client related helpers
* ph-web
    * Other high-level abstraction for servlets, file-upload and web scopes
* ph-sitemap (since v9.0.0)
    * Containing Sitemap generation helper
* ph-xservlet (since v9.0.0)
    * Contains an extended Servlet framework (XServlet is just a name I gave it internally and not an official name)
* ph-jsch (since v9.2.0)
    * Helper around JSch - for SSH, SCP and SFTP connections  
* ph-web-bom (since v11.5.1)
    * Bill of Materials (BOM) containing all ph-web artifacts

Previous modules:
* ph-http (was moved to ph-commons for their v12)
    * Contains special HTTP related helpers 
  
# Maven usage

Add the following to your pom.xml to use this artifact, replacing `x.y.z` with the effective version number:

```xml
<dependency>
  <groupId>com.helger.web</groupId>
  <artifactId>ph-web</artifactId>
  <version>x.y.z</version>
</dependency>
```

or to use it as a BOM put that in your `<dependencyManagement>` section:

```xml
<dependency>
  <groupId>com.helger.web</groupId>
  <artifactId>ph-web-bom</artifactId>
  <version>x.y.z</version>
  <type>pom</type>
  <scope>import</scope>
</dependency>
```

Note: prior to v11.5.1 there was no dedicated BOM and `ph-web-parent-pom` had to be imported instead.

Note: prior to v9.3.0 the Maven groupId was `com.helger`.

# News and noteworthy

v11.6.0 - work in progress
* Requires at least ph-commons 12.9.4
* Updated to Apache httpclient 5.7, httpcore 5.5.1 and JSch 2.28.9
* Added the new class `CWebVersion` in `ph-web` with the constants `BUILD_VERSION` and `BUILD_TIMESTAMP`, read from the build-time generated `ph-web-version.properties`
* The HTTP `TRACE` handler no longer wraps echoed header values in double quotes (see [ph-commons#71](https://github.com/phax/ph-commons/issues/71))
* Deprecated the quoting of whole HTTP header values for removal: `UnifiedResponseDefaultSettings.DEFAULT_HTTP_HEADER_VALUES_QUOTE_IF_NECESSARY`, `UnifiedResponseDefaultSettings.isHttpHeaderValuesQuoteIfNecessary`/`setHttpHeaderValuesQuoteIfNecessary` and `UnifiedResponse.isHttpHeaderValuesQuoteIfNecessary`/`setHttpHeaderValuesQuoteIfNecessary`.
  The default was already `false` (see [ph-commons#71](https://github.com/phax/ph-commons/issues/71))
* Added the new `HttpClientSettings` property `cookieManagementEnabled` (configuration key `http.cookies.enabled`) to disable the cookie handling of the HTTP client.
  The default stays `true` (see [phoss-ap#160](https://github.com/phax/phoss-ap/issues/160)).
  `IHttpClientSettings.isCookieManagementEnabled ()` is a `default` method, so that existing implementations keep compiling
* `HttpClientRetryStrategy` is now based on `DefaultRequestRetryStrategy` instead of the deprecated `DefaultHttpRequestRetryStrategy` of httpclient 5.7, and `HttpClientFactory.createRequestRetryStrategy` returns a `RequestRetryStrategy`.
  **Migration:** this is an incompatible change for code that overrides `createRequestRetryStrategy` or relies on the superclass of `HttpClientRetryStrategy`.
  Subclasses that override `handleAsIdempotent` keep working, but the method is deprecated for removal - override `isIdempotent` instead
* Deprecated the `HttpClientSettings` property `evictIdleConnectionsAfter` (configuration key `http.connection.evict-idle-after`) for removal, because httpclient 5.7 deprecated the eviction of idle connections.
  A configured value now only enables the eviction of expired connections, the idle time itself is ignored.
  If the configuration key is used, a warning is logged.
  Use `evictExpiredConnections` (configuration key `http.connection.evict-expired`) instead.
* Values controlled by a remote party (request URL, headers, parameters, cookies, upload file names, User-Agent and UAProf headers) are escaped with `LogEscapeHelper` before they are logged
* `NetworkPortHelper.checkPortOpen` reports every `ConnectException` as `PORT_IS_CLOSED` and no longer evaluates exception message texts; other `IOException`s are reported as `GENERIC_IO_ERROR`
* `NaptrResolver` and `NaptrLookupResult` now copy the passed record list, so that they are really immutable
* `EXMLSitemapChangeFequency` now implements `IHasID<String>` and has the new method `getFromIDOrNull`
* `AbstractSessionFactoryBuilder` (ph-jsch) now implements `IBuilder<ISessionFactory>`
* `EmailGlobalSettings` stores the email data transport listeners in a `CallbackList`, so the same listener is registered only once
* Added missing thread-safety, nullability, stream ownership, `@GuardedBy` and collection return annotations, and annotated planned API changes with `@ChangeNextMajorRelease`
* All methods that always throw an `UnsupportedOperationException` are annotated with `@UnsupportedOperation`

v11.5.2 - 2026-11-27
* Documented that the non-proxy hosts (`http.proxy.nonProxyHosts`) are compared exactly and do not support wildcards like `192.168.*`
* Added `UnifiedResponse.setLastModified (OffsetDateTime)`, which is unambiguous during a daylight saving time change

v11.5.1 - 2026-11-14
* Added the new BOM artifact `ph-web-bom` that contains only the ph-web artifacts.
  It should be used instead of `ph-web-parent-pom` for importing.

v11.5.0 - 2026-11-11
* Requires at least ph-commons 12.6.0
* Added the new `HttpClientSettings` properties `validateAfterInactivity`, `evictIdleConnectionsAfter` and `evictExpiredConnections` to reduce stale pooled connections (a common cause of `NoHttpResponseException`).
  They can also be set via the configuration keys `http.connection.validate-after-inactivity`, `http.connection.evict-idle-after` and `http.connection.evict-expired`.
  By default nothing changes: the validation period of Apache HttpClient is kept and no background eviction happens.
* Added the new `HttpClientSettings` property `disableAutomaticRetries` (configuration key `http.retry.automatic.disabled`) to disable all automatic retries of Apache HttpClient.
  Until now, a retry count of `0` still meant that Apache HttpClient used its default retry strategy (one retry, e.g. for HTTP status codes `429` and `503`, honouring any `Retry-After` value without a limit).
  This is useful if retries are handled on a higher level. By default nothing changes.
* Security fixes:
  * Fixed a possible endless loop in `MultipartStream` when a multipart boundary is too long for the processing buffer (the same issue as CVE-2014-0050 in Commons FileUpload). Such requests are now rejected with a `FileUploadException`.
  * Fixed temporary upload files not being deleted at the end of a request when several files were uploaded under the same field name.
  * `DiskFileItemFactory` no longer keeps every temporary file name until shutdown: an entry is removed as soon as its `DiskFileItem` deletes or moves the file. Form field items are deleted directly after their value was read. Added a new `DiskFileItem` constructor with a release handler.
  * Added a limit for the number of parts (files and form fields) of a multipart request, to prevent resource exhaustion with many tiny parts (similar to CVE-2023-24998 in Commons FileUpload).
    `AbstractFileUploadBase.setFileCountMax (long)` sets it (default: unlimited) and throws the new `FileCountLimitExceededException` if it is exceeded.
    `RequestMultipartHelper` uses a default of 1,000 parts, configurable via `setMaxPartCount (long)`. The maximum request size (default 100 MB) is now configurable via `setMaxRequestSize (long)`.
  * Fixed a path traversal in `ScpFile.copyTo (File)`: file names sent by the remote server that are empty, `.`, `..` or contain `/` or `\` are now rejected with an `IOException`.
  * The remote path of SCP commands is now single-quoted, so it is no longer interpreted by the remote shell. Note: shell expansion like `~` or globs no longer happens.
  * `RequestLogger`, `LoggingFilter` and `UnifiedResponse` no longer log the values of the `Authorization`, `Proxy-Authorization`, `Cookie` and `Set-Cookie` headers or cookie values. Added the new class `SensitiveHeaderHelper` for this.
  * The default `TRACE` handler of `AbstractXServlet` no longer echoes the `Authorization`, `Proxy-Authorization`, `Cookie` and `Set-Cookie` request headers.
  * Errors in asynchronous XServlet request processing now result in HTTP status `500` with a generic plain text message, instead of status `200` with the exception details.
  * `UnifiedResponse.setContentDispositionFilename` now replaces control characters (including CR and LF) in the filename.
  * SMTP debug mode no longer logs the authentication exchange by default, so credentials are not written to stdout.
    Added the new property `ISMTPSettings.isDebugSmtpAuth ()` (default `false`, XML attribute `debugsmtpauth`) to explicitly enable it again (`mail.debug.auth`). It is only effective if `isDebugSMTP ()` is enabled as well.
  * The log message on immediate mail queue stop now shows the number of unsent mails instead of their full content.
  * `UserAgentDatabase` and `UAProfileDatabase` now remember at most 10,000 unique entries (`MAX_UNIQUE_USER_AGENTS` and `MAX_UNIQUE_UA_PROFILES`), so that arbitrary request headers can no longer grow them without limit. They now use an `LRUSet`, so the eldest entries are removed when the limit is reached.
* `XMLSitemapURLSet.MAX_FILE_SIZE` was increased from 10 MB to 50 MB, according to the current sitemaps.org specification
* Fixed the "deflate" response encoding in `ResponseHelper.getBestSuitableOutputStream`: it now writes a zlib stream (`DeflaterOutputStream`) instead of a ZIP archive that clients could not decode
* Fixed `ServletContextPathHolder.hasServletContextPath ()` checking the custom context path instead of the servlet context path
* `SafeHttpServletRequest.getContextPath ()` and `RequestHelper.getRequestURIDecoded` no longer throw an exception if the context path holder is not initialised
* Fixed `LoggingHttpServletRequestWrapper.getParameter` returning the string `"null"` instead of `null` for a missing parameter
* `LoggingFilter` now logs the client address instead of the server address as the sender
* `LoggingHttpServletResponseWrapper` now reuses one `PrintWriter` and flushes it before reading the content, so that output written via `getWriter ()` is no longer lost
* `LoggingServletInputStream.isFinished ()` now only returns `true` once all content was read
* Fixed the `If-Unmodified-Since` handling of `XServletHandlerToSimpleHandler` according to RFC 9110 section 13.1.4: a resource modified after the provided date now results in `412 Precondition Failed`, an unmodified resource is processed normally (previously both cases could result in `304 Not Modified`). It is now evaluated before `If-Modified-Since` and `If-None-Match` (RFC 9110 section 13.2.2).
* `XServletHandlerToSimpleHandler` now ignores `If-Modified-Since` if `If-None-Match` is present (RFC 9110 section 13.1.3)
* Fixed the statistics counter names of `XServletHandlerToSimpleHandler` from `if-unon-match` to `if-none-match`
* `AbstractXServlet` no longer registers a default `TRACE` handler - `TRACE` requests now result in `405 Method Not Allowed`. `XServletHandlerTRACE` can still be registered manually.
* Fixed `AbstractXFilter` passing the original response instead of the status aware response wrapper down the filter chain
* `LoggingHttpServletRequestWrapper` now buffers at most 1 MB of the request body in memory (new constructor parameter and `LoggingFilter` init parameter `maxBufferedContentSize`). The remaining body is passed on unmodified but not logged.
* Clarified in the Javadoc of `AbstractFileUploadBase` that a file size maximum &le; 0 means unlimited
* `IXServletLowLevelFilter.afterRequest` is now called as documented, even if `beforeRequest` returned `BREAK`
* `FileSizeLimitExceededException` now contains the correct file name
* Fixed the debug connection manager of `HttpClientFactory` ignoring the configured connection request timeout
* Fixed a `NullPointerException` in `HttpClientHelper.createCredentials (HttpProxyConfig)` if only a password but no user name is configured
* Fixed `NetworkPortHelper.checkPortOpen` never returning `PORT_IS_CLOSED` for a refused connection, and a possible `NullPointerException` there
* `NaptrResolver.getAppliedNAPTRRegEx` now returns `null` for an invalid regular expression or replacement from DNS, instead of throwing an exception
* `DNSResolver.dnsResolve` now returns `null` for hosts that only resolve to an IPv6 address, instead of a wrong IPv4 address
* Fixed SCP downloads reading past the end of a file entry, which could make the transfer hang. SCP writes exceeding the declared file size are now rejected.
* `ScpConnection`, `ScpFileInputStream` and `ScpFileOutputStream` no longer leak the SSH session if opening or closing fails
* `ScpFile.copyTo (File)` now applies the remote file mode after the local file was created
* Fixed `ChannelSftpHelper.mkdir` creating relative directories under a duplicated working directory path
* `TunnelConnectionManager.close ()` no longer throws a `NullPointerException` if no tunnel connections were set, and session factories for shared path prefixes are now reused
* Reading back an email without a sender (e.g. from the failed mail queue) no longer throws a `NullPointerException`
* `MailAPI.queueMails` no longer throws a `NullPointerException` if queuing failed without an exception (e.g. on thread interruption)
* Generic SMTP send errors are now logged with the full exception instead of only its cause
* `EmailGlobalSettings.enableJavaxMailDebugging` now targets the Angus Mail loggers and `isJavaxMailDebuggingEnabled ()` no longer throws a `NullPointerException`
* `XMLSitemapURL` now rejects a NaN priority and no longer writes the priority in scientific notation (e.g. `1.0E-4`), which is not a valid `xs:decimal`
* `UserAgent.toString ()` now includes the Konqueror information
* Fixed various typos and copy-paste errors in Javadoc, log messages and documentation

v11.4.8 - 2026-10-23
* `UnifiedResponse` now also sends the `Cache-Control` header for non-error status codes without content (e.g. `304 Not Modified` or `204 No Content`).
  Previously it was silently dropped, but RFC 9110 requires a `304` to carry the same `Cache-Control` as the respective `200` response.
  Error status codes (>= 400) without content are unchanged.

v11.4.7 - 2026-10-08
* Added optional DNSSEC validation for NAPTR lookups via `NaptrLookupBuilder.dnsSecValidation (boolean)` (disabled by default).
  If enabled, the chain of trust is validated locally with dnsjava's `ValidatingResolver`, starting at the IANA root trust anchors (KSK-2017 and KSK-2024), and every response that is not validated as secure results in the new status `ENaptrLookupStatus.DNSSEC_VALIDATION_FAILED`.
  Custom trust anchors can be provided via `NaptrLookupBuilder.dnsSecTrustAnchors (String)`.
  Note: the used DNS servers must forward the DNSSEC records - otherwise every lookup fails
* The DNSSEC validating resolvers, including the validated keys, are reused via the new `IDnsSecValidatingResolverCache`.
  The global default `DnsSecValidatingResolverCache.getDefaultInstance ()` can be replaced, or a specific cache can be set via `NaptrLookupBuilder.dnsSecResolverCache (...)`.
  Validated keys are cached for at most 1 hour (and never longer than their TTL), configurable via `NaptrLookupBuilder.dnsSecKeyCacheMaxTtl (Duration)`
* Added `NaptrLookupResult.getDnsSecStatus ()` with the new enum `EDnsSecValidationStatus`
* Added the new package `com.helger.dns.dnssec` with `DnsSecHelper`, `DnsSecStatusRecordingResolver`, `DnsSecValidatingResolverKey`, `IDnsSecValidatingResolverCache` and `DnsSecValidatingResolverCache`

v11.4.6 - 2026-09-23
* `NaptrLookup.lookupResult` now only retries a lookup via TCP, if the UDP lookup ended in a transient failure (see `ENaptrLookupStatus.isRetryable`).
  Previously every non-successful UDP result - including the definitive `HOST_NOT_FOUND` and `TYPE_NOT_FOUND` - lead to a second lookup via TCP, which effectively doubled the runtime of every unresolvable lookup.
  Note: a truncated UDP response is already retried via TCP by dnsjava itself, inside `SimpleResolver`
* `NaptrLookup.lookupResult` now applies the configured timeout to the resolvers contained in the `ExtendedResolver` as well.
  Previously only the timeout of the `ExtendedResolver` itself was altered, because `ExtendedResolver.setTimeout` deliberately does not propagate to the contained resolvers
* `ResolverHelper.createExtendedResolver` now assigns a smaller timeout to each contained resolver than to the `ExtendedResolver` itself, as required by dnsjava.
  Previously both used the same value, so that the overall timeout was already reached when the first contained resolver timed out - neither a second DNS server nor a retry was ever tried
* Added new static methods `ResolverHelper.setTimeout (ExtendedResolver, Duration)` and `ResolverHelper.getSingleResolverTimeout (Duration)` as well as the new constant `ResolverHelper.SINGLE_RESOLVER_TIMEOUT_DIVISOR`

v11.4.5 - 2026-09-04
* `HttpClientFactory` now caches the system default trust store (JRE `cacerts` or `javax.net.ssl.trustStore`) in memory, instead of loading it for each created HTTP client with revocation checking enabled.
  The cache is automatically invalidated if the trust store source (path, type, password, file modification date or file size) changes
* Added new static methods `HttpClientFactory.getSystemDefaultTrustStore ()` and `HttpClientFactory.clearSystemDefaultTrustStoreCache ()`

v11.4.4 - 2026-08-30
* Updated to httpclient 5.6.4
* Updated to JSch 2.28.7
* `NaptrLookup.lookupResult` now also logs the configured custom DNS servers, if any are present.
* Added method `UnifiedResponse.setContentUtf8`
* Added new static method `HttpProxySettings.forEachNonProxyHostsFromPipeString (String, Consumer)` to parse a piped non-proxy host string like `127.0.0.1 | localhost` into an arbitrary consumer.
  `HttpProxySettings.addNonProxyHostsFromPipeString` now delegates to it
* `HttpClientSettingsConfig.getHttpProxyObject` now also treats an empty proxy host name as "no proxy", instead of only a `null` one

v11.4.3 - 2026-08-03
* Added new class `SafeHttpServletRequest` as an `HttpServletRequestWrapper` that catches the "recycled facade" runtime exceptions on all accessor methods.
  Use `SafeHttpServletRequest.wrap (...)` to wrap incoming requests without double wrapping.
* Incoming requests are now wrapped in a `SafeHttpServletRequest` when a request web scope is created (`WebScopeManager.onRequestBegin`) and when re-obtained from the async context (`ExtAsyncContext.getRequest`).
  This avoids "The request object has been recycled" errors e.g. from the long running request monitor.
* Deprecated the `ServletHelper.getRequestXXX` / `setRequestAttribute` workaround methods in favor of `SafeHttpServletRequest`.
* Migrated all internal direct `HttpServletRequest` accessor usages (`RequestHelper`, `RequestLogger`, `RequestParamMap`, `SessionHelper`, `UAServletHelper`, the file-upload `ServletRequestContext`, the gzip response wrappers, and the XServlet handlers/filters) to route through `SafeHttpServletRequest`.

v11.4.2 - 2026-07-17
* Updated to httpclient 5.6.2
* `HttpClientSettingsConfig` now logs the deprecation warning for a legacy per-unit-suffix configuration key (`.millis`/`.seconds`/`.minutes`/`.hours`) only once per key, instead of on every access.

v11.4.1 - 2026-05-22
* `HttpClientSettingsConfig.assignConfigValuesForProxy(...)` no longer requires `http.proxy.enabled=true` to apply the proxy configuration. 
  The presence of `http.proxy.host` and `http.proxy.port` is now sufficient to activate the proxy; 
  `http.proxy.enabled` is only honored as an explicit kill-switch when set to `false`

v11.4.0 - 2026-05-01
* Removed OSGI bundling
* Updated to ph-commons 12.2.5
* `HttpClientSettings` now derives the default for `revocationCheckSoftFail` from `CertificateRevocationCheckerDefaults.isAllowSoftFail()` instead of a hardcoded `false`; the constant `DEFAULT_REVOCATION_CHECK_SOFT_FAIL` is deprecated
* `HttpClientSettingsConfig` now parses the `http.tls.revocation.mode` property via `ERevocationCheckMode.getFromIDOrNull(...)` instead of `valueOf(...)`
* `HttpClientFactory.createTlsSocketStrategy()` now consistently honors `tlsConfigurationMode` and `hostnameVerifier` when no custom `SSLContext` and no revocation check are configured; previously these settings were silently ignored on that path and `DefaultClientTlsStrategy.createSystemDefault()` defaults were used instead
* `HttpClientFactory.createRevocationSSLContext()` now throws `IllegalArgumentException` (via `ValueEnforcer`) when called with `RevocationCheckMode.NONE`; previously it returned `null`.
  Callers (including subclasses) must check `RevocationCheckMode` before invoking
* `HttpClientSettingsConfig` duration/timeout keys (`http.retry.interval`, `http.timeout.connectionrequest`, `http.timeout.connect`, `http.timeout.response`) now accept a unit-less value parsed via `IConfig.getAsConfigDuration` (e.g. `21s`, `34m`, `2h`, `2d 5m 23ms`).
* The per-unit-suffix variants of those keys (`.millis`, `.seconds`, `.minutes`, `.hours`) are still read but now log a deprecation warning when used.
  They will be removed in a future major version
* Added `ENaptrLookupStatus` enum and `NaptrLookupResult` class so callers of `NaptrLookup` can distinguish between "no NAPTR record exists" (NXDOMAIN / NODATA — `isFunctionalNotFound()`) and "DNS infrastructure failure" (SERVFAIL / network error — `isTechnicalFailure()` / `isRetryable()`).
  Resolves [#6](https://github.com/phax/ph-web/issues/6) - thx @wildhai
* Added `NaptrLookup.lookupResult()` and `NaptrLookupBuilder.lookupResult()` returning `NaptrLookupResult`.
  The existing `lookup()` method is unchanged — it now delegates to `lookupResult().getRecords()`

v11.3.0 - 2026-04-22
* Added certificate revocation checking (CRL/OCSP) support to `HttpClientSettings` via `setRevocationCheckMode(ERevocationCheckMode)` and `setRevocationCheckSoftFail(boolean)`
* `HttpClientFactory` now builds a PKIX revocation-enabled `SSLContext` when a revocation check mode other than `NONE` is configured
* Added configuration properties `http.tls.revocation.mode` and `http.tls.revocation.soft-fail` to `HttpClientSettingsConfig`
* Added `ObjectInputFilter` deserialization protection to `SessionWebScopeActivator` and `DiskFileItem`
* Deprecated `IFileItem.getName()` and `IFileItemStream.getName()` — use `getNameSecure()` instead
* `getNameSecure()` now also strips path components (both `/` and `\`) in addition to replacing invalid characters
* Reduced default `MAX_REQUEST_SIZE` for multipart uploads from 5 GB to 100 MB

v11.2.6 - 2026-04-15
* Added `CapturingTlsSocketStrategy` to capture remote TLS peer certificates after HTTPS requests via `HttpContext` attributes

v11.2.5 - 2026-03-27
* Fixed double retry issue in `NaptrLookup` - retries are now only handled by the `ExtendedResolver`, avoiding multiplicative retry behavior
* Changed `NaptrLookup` TCP fallback to trigger on any non-successful UDP result, not just `TRY_AGAIN`
* Fixed domain name trailing dot inconsistency in `NaptrResolver.Builder.domainName(Name)`
* Improved error message for invalid domain names in `NaptrResolver.Builder`

v11.2.4 - 2026-03-16
* Added new class `ChannelSftpHelper`

v11.2.3 - 2026-03-02
* Disabled TLS 1.0 and 1.1 for connections in `HttpClientSettings` by default
* Fixed some minor security issues

v11.2.2 - 2026-03-02
* Updated JSch to the fork from https://github.com/mwiede/jsch
* Changed the default `max-age` of the `Strict-Transport-Security` header to 2 years

v11.2.1 - 2026-01-10
* Updated to Apache HttpCore 5.4
* Updated to Apache HttpClient 5.6
* Extended the API of `HttpClientSettingsConfig` so that only specific setting parts can be configured
* Less logging in case of failed DNS NAPTR resolution

v11.2.0 - 2025-11-16
* Updated to ph-commons 12.1.0
* Using JSpecify annotations

v11.1.2 - 2025-10-23
* Extended `NaptrResolver` to have a custom flags resolver
* Added new method `StaticServerInfo.clearDefault()`

v11.1.1 - 2025-10-03
* Updated to Apache HttpCore v5.3.6
* `AbstractXFilterUnifiedResponse` can now create a custome `UnifiedResponse` object

v11.1.0 - 2025-09-18
* `HttpClientFactory` can now also apply itself onto a `HttpAsyncClientBuilder`
* The return types if `HttpClientFactory.(createTlsSocketStrategy|createCustomTlsSocketStrategy)` needed to be changed to `DefaultClientTlsStrategy`

v11.0.0 - 2025-08-25
* Requires Java 17 as the minimum version
* Updated to ph-commons 12.0.0
* Updated to Servlet Spec 6.0.0 and JakartaEE 10
* Submodule `ph-http` was moved to `ph-commons` (with the change group ID `com.helger.commons`!)
* Removed all code marked as deprecated for removal

v10.5.2 - 2026-07-17 [backport]
* Updated to Apache HttpCore 5.4.3 and HttpClient 5.6.2

v10.5.1 - 2025-08-12
* Added new classes `HttpForwardedHeaderHop` and `HttpForwardedHeaderParser` to deal with RFC 7239 HTTP header `Forwarded`

v10.5.0 - 2025-08-12
* Deprecated `UnifiedResponse.setEnableXSSFilter` and `UnifiedResponseDefaultSettings.setEnableXSSFilter`
* Added `HttpClientSettings.(is|set)ProtocolUpgradeEnabled` to configure the HTTP protocol upgrade from http to https
* Added new classes `(I)HttpProxySettings` to extract the proxy settings
* Extended interface `IHttpClientSettings` with new methods `getGeneralProxy()`, `getHttpProxy()` and `getHttpsProxy()`. See [#4](https://github.com/phax/ph-web/issues/4) - thx @TrinhNg 
* Deprecated methods `IHttpClientSettings.getProxyHost()`, `.getProxyCredentials()` and `.nonProxyHosts()` in favour of the indirected ones via `getGeneralProxy()` 
* Deprecated class `ETLSConfigurationMode_2018_10`

v10.4.3 - 2025-07-10
* Updated to Apache HttpClient v5.5
* Added new default methods `IRequestParamContainer.isCheckBoxCheckedNoHiddenField`

v10.4.2 - 2025-04-24
* Updated to Apache HttpClient v5.4.4 to fix CVE-2025-27820

v10.4.1 - 2025-04-11
* Added new class `HttpClientUrlDownloader`

v10.4.0 - 2025-02-25
* Added new classes `ResponseHandlerJsonObject` and `ResponseHandlerJsonArray`
* Deprecated classes `CSP2(Directive|Policy|SourceList)` in favour of `CSP(Directive|Policy|SourceList)` as CSV v3 stuff was integrated
* Added new predefined `CSPDirective` factory methods

v10.3.0 - 2025-02-03
* Updated to dnsjava 3.6.3
* Reversed the dependency between ph-servlet and ph-useragent (incompatible change)
* Removed the deprecated methods in `RequestHelper` and `IRequestWebScopeWithoutResponse` and `UnifiedResponse` related to the user agent
* Created new classes `UAProfileHeaderProviderHttpServletRequest` and `UAServletHelper`

v10.2.0 - 2025-01-21
* Updated to Apache HttpClient v5.4.x
* Replaced HttpClient `ConnectionSocketFactory` with `TlsSocketStrategy`
* Modified API of `HttpclientFactory` to use `TlsSocketStrategy`

v10.1.9 - 2024-07-29
* Updated to dnsjava 3.6.0 fixing CVE-2024-25638

v10.1.8 - 2024-03-27
* Updated to ph-commons 11.1.5
* Created Java 21 compatibility

v10.1.7 - 2024-01-07
* Fixed the DNS query type in `NonCachingDnsResolver.createDefaultLookup()` to not use `ANY`

v10.1.6 - 2024-01-05
* Updated to Apache HttpClient v5.3
* `HttpClientFactory.createConnectionManager` now returns a logging version if `HttpDebugger.isEnabled ()`
* Deprecated all methods regarding `IUserAgent` and `BrowserInfo` in the request and response helpers - they are out of date and the inclusion in the base API will be removed

v10.1.5 - 2023-08-06
* Wrapped additional `HttpServletRequest` methods in `ServletHelper`

v10.1.4 - 2023-07-31
* Updated to ph-commons 11.1

v10.1.3 - 2023-07-26
* Introduced `ServletHelper.getHeader` to work around a Tomcat error

v10.1.2 - 2023-07-24
* Updated to ph-commons 11.0.5
* Introduced `ServletHelper.getAttribute` to work around a Tomcat error

v10.1.1 - 2023-04-29
* Updated to ph-commons 11.0.4
* Improved handling of Surrogate characters in request parameters

v10.1.0 - 2023-02-24
* Using Servlet API 5.0.0 as the baseline: JakartaEE 9, Java 11+, Apache Tomcat v10.0.x, Jetty 11.x
* Using Eclipse Angus 2.0.1 for mailing
* Switched all namespaces from `javax.servlet` to `jakarta.servlet`

v10.0.2 - 2025-05-05 (backport)
* Updated to Apache HttpClient v5.4.4 to fix CVE-2025-27820
* Updated to dnsjava 3.6.3
* Updated to ph-commons 11.2.1

v10.0.1 - 2023-02-05
* Using Servlet API 4.0.1 as the baseline: JakartaEE 8, Java 11+, Apache Tomcat v9.x, Jetty 10.x
* Using Jakarta Mail 2.0.1 (because Bouncycastle is not yet available for Eclipse Angus)

v10.0.0 - 2023-02-01
* Using Java 11 as the baseline
* Updated to ph-commons 11
* Updated to Jakarta Mail 2.0.1
* Updated to Apache HttpClient v5.2.x
* Updated to dnsjava 3.5.2
* Deprecated `IHttpClientSettings.isUseSystemProperties`
* Removed all deprecated methods
* Added TLS 1.3 as the preferred TLS method
* Added new class `HttpClientSettingsConfig` to consistently configure `HttpClientSettings` via `IConfig`

v9.7.2 - 2022-10-18
* The class `ResponseHandlerXml` no longer uses ISO-8859-1 as the default charset if none was specified
* The class `ResponseHandlerMicroDom` no longer uses ISO-8859-1 as the default charset if none was specified
* The class `ResponseHandlerString` no has the possibility for a fallback charset
* Improved the JSCH session handling code

v9.7.1 - 2022-08-17
* Changed in `HttpClientSettings` from `*ConnectionTimout` to `*ConnectTimeout` to be consistent
* Added `(set|is)RetryAlways` in `HttpClientSettings` to allow to retry idempotent requests as well

v9.7.0 - 2022-08-17
* Updated to dnsjava 3.5.1
* Updated to Apache HttpClient v5 - backwards incompatible change
* Made `MockServletContext` and `MockServletPool` thread-safe. See https://github.com/phax/phase4/issues/92

v9.6.4 - 2022-05-09
* Updated to dnsjava 3.5.0
* The default value of `UnifiedResponse.allowContentOnStatusCode` is now `true`
* Added the method `AcceptMimeTypeList.getPreferredMimeType`
* Added the method `HttpClientFactory.httpClientSettings`
* Extended the `ExtendedHttpResponseException` API
* Fixed potential NPE in `RequestHelper.getRequestURIEncoded`

v9.6.3 - 2022-01-04
* Updated to Apache httpcore 4.4.15
* Updated to dnsjava 3.4.3
* Class `ResponseHandlerJson` now has a configurable fallback charset
* Class `UnifiedResponse` now supports silent mode

v9.6.2 - 2021-11-24
* Updated to dnsjava 3.4.2

v9.6.1 - 2021-05-31
* Updated to ph-commons 10.1
* Updated to Jakarta Mail 1.6.7
* Usage of HTTP "keep-alive" can now be configured via the `IHttpClientSettings`
* Created class `RequestTrackerSettings` to improve request tracking configuration

v9.6.0 - 2021-03-22
* Updated to ph-commons 10

v9.5.3 - 2021-03-03
* Extended `MailTransport` with default properties (e.g. for using other transport implementations)

v9.5.2 - 2021-01-11
* Updated to Apache httpcore 4.4.14
* Fixed the NAPTR resolution to be compatible with https://issues.oasis-open.org/browse/BDXR-29
* Made the `ConnectionReuseStrategy` customizable in `HttpClientFactory`

v9.5.1 - 2020-11-25
* Fixed an endless recursion in `NonCachingDnsResolver`

v9.5.0 - 2020-11-18
* Reverted back to Jakarta Mail 1.6.5 (because BouncyCastle is still on the old version)
* Reverted back to Jakarta Activation 1.2.2 (because BouncyCastle is still on the old version)
* Removed the default DNS servers for usage with the NAPTR record resolution
* Added a new class `NaptrLookup` to provide a more flexible NAPTR resolution logic
* The class `NaptrResolver` was changed to also use the builder pattern

v9.4.0 - 2020-11-13 (don't use)
* Updated to Apache httpclient 4.5.13
* Updated to dnsjava 3.3.1
* Updated to Jakarta Mail 2.0.0 (requiring Jakarta Activation as well)
* Extended CSP directives to also support `manifest-src`, `prefetch-src`, `worker-src` and `base-uri`
* Extended `HttpBasicAuth` API with a static method to create the header value
* Extended the `Accept*HeaderList` classes to also provide the String representation via `getAsHttpHeaderValue`

v9.3.4 - 2020-09-17
* `NaptrResolver` received a more flexible service name resolution
* Updated to Jakarta JAXB 2.3.3

v9.3.3 - 2020-08-30
* Updated to ph-commons 9.4.7

v9.3.2 - 2020-08-18
* Updated API in ph-xservlet

v9.3.1 - 2020-07-15
* Updated to ph-commons 9.4.6
* Deprecated `AcceptMimeTypeHandler.safeParseMimeType`
* Updated predefine MIME types list
* Updated to dnsjava 3.2.2

v9.3.0 - 2020-05-26
* Extracted ph-dns as a separate subproject
* Changed Maven groupId to `com.helger.web`
* Removed deprecated methods from previous versions

v9.2.0 - 2020-05-25
* Updated to dnsjava 3.1.0
* Updated to ph-commons 9.4.4 
* Extracted ph-jsch as a separate subproject

v9.1.12 - 2020-03-30
* Fixed a potential dead lock when shutting down RequestTracker

v9.1.11 - 2020-03-29
* Updated to Apache httpclient 4.5.12
* Updated to Jakarta Mail 1.6.5
* Updated the default TLS configuration modes to reflect the current situation 
* Changed `ETLSConfigurationMode` to `ETLSConfigurationMode_2020_02` to indicate the date of effectiveness
* `LoggingLongRunningRequestCallback` now logs the remote address of the request by default
* Updated to ph-commons 9.4.0

v9.1.10 - 2020-02-18
* Updated to dnsjava 3.0.0
* All `getRequestURI` and `getRequestURL` methods were split in `...Encoded` and `...Decoded` methods for improved handling of URL encoding

v9.1.9 - 2020-02-16
* Extended `HttpClientSettings` with a customizable user agent string
* Added Apache HttpClient `PrivateKeyStrategy` and `TrustStrategy` implementations
* Extended `HttpClientSettings` with "follow redirect" setting
* Made `HttpClientSettings` clonable
* Simplified public `IEmailData` API for the receivers to use mutable lists
* `XServlet` filter and handler are no longer `Serializable`

v9.1.8 - 2020-02-14
* Extracted `HttpClientSettings` from `HttpClientFactory`
* Extended customization options of `HttpClientSettings`
* Improved error resilience

v9.1.7 - 2020-02-13
* Added explicit `HttpClientFactory.setProxyCredentials` method
* `HttpClientHelper.createRequest` now also supports `PATCH`
* `XServletFilterConsistency` has now a silent mode
* Disabled the default debug logging in the HTTP `ResponseHandler`    

v9.1.6 - 2020-02-07
* Updated to Apache httpcore 4.4.13
* Updated to Apache httpclient 4.5.11
* Enforcing commons-codec 1.14
* Changed HttpClient to not use commons-codec but SLF4J instead
* Improved error resilience

v9.1.5 - 2019-12-11
* Optimized logging
* Updated the `META-INF/mime.types` file with the latest MIME types
* `ServletContextPathHolder` uses the silent mode by default
* Added new class `PhMimetypesFileTypeMap` to enforce the loading of "META-INF/mime.types" from this project
* Removed "META-INF/mime.types" from "ph-smtp" and "ph-httpclient" projects
* Fixed NPE in `ProxySettingsManager`

v9.1.4 - 2019-10-08
* Updated to Apache httpcore 4.4.12
* Updated to Apache httpclient 4.5.10
* Extended `UnifiedRepsonse` and `UnifiedResponseDefaultSettings` API to make HTTP header value unification and quoting customizable.
* Updated to Jakarta dependencies
* `AbstractXServlet.destroy` is no longer final

v9.1.3 - 2019-08-28
* Updated to Apache httpclient 4.5.9
* Updated to ph-commons 9.3.6
* Added new method `IRequestWebScopeWithoutResponse.getURI()`
* `HttpDebugger` is disabled by default
* `AcceptMimeTypeHandler.safeParseMimeType` now automatically tries to decode RFC 2616 encoded values

v9.1.2 - 2019-06-05
* Updated to Apache httpclient 4.5.8
* Updated to ph-commons 9.3.3
* Added new method `LocalDateTime IWebScope.getScopeCreationDateTime ()`
* Added new class `NetworkOnlineStatusDeterminator` in `ph-network`

v9.1.1 - 2019-02-17
* Updated to JSch 0.1.55
* Updated to Apache httpcore 4.4.11
* Updated to Apache httpclient 4.5.7
* `XServletSettings` got a setting to set the `X-Frame-Options` HTTP header with a default value of `SAMEORIGIN`
* `XServletFilterSecurityHttpReferrerPolicy` adds the header before the request instead of afterwards
* Removed deprecated methods in classes `RequestField` and `SessionBackedRequestField`
* `HttpClientFactory` can now handle "non proxy hosts" as well

v9.1.0 - 2018-11-22
* Fixed potential NPE in `EmailAttachmentMicroTypeConverter` if the attachment cannot be read
* By default all request param values are now also Unicode normalized
* Added possibility to specify a custom "param value cleanser" using `RequestWebScope.setParamValueCleanser`
* Requires ph-commons 9.2.0

v9.0.5 - 2018-10-11
* Changed `IContentTransferEncoding` to deliver a full codec and not just a decoder
* Extended `NetworkPortHelper` with a remote port status checker
* Added new package `com.helger.http.tls` with TLS version and configuration enums

v9.0.4 - 2018-09-17
* Added forbidden character check in request parameter value handling

v9.0.3 - 2018-09-14
* Added new class `AbstractXFilterUnifiedResponse`
* `IRequestParamMap` was extended to easily retrieve trimmed values as well
* Updated to javax.mail 1.6.2
* Extended `CSP2SourceList` to support kyword `'none'`
* Extended `CSP2Policy` with new default directives
* Fixed potential stack overflow in RequestParamMap

v9.0.2 - 2018-07-24
* Fixed OSGI ServiceProvider configuration
* Requires ph-commons 9.1.3
* Fixed `XServlet` status reset in case Servlet init failed
* Added classes around `RequestFieldDataMultiValue`
* Updated to Apache HttpCore 4.4.10
* Reworked the ph-network/proxy handling (in an incompatible way)
* Added `IRequestParameter.getAsStringTrimmed`

v9.0.1 - 2018-04-18
* Updated to javax.mail 1.6.1
* Removed exclusion of javax.activation
* `AbstractXServlet` is now derived from `HttpServlet` and no longer from `GenericServlet`
* Extended `HttpClientFactory` methods slightly

v9.0.0 - 2017-12-20
* Updated to javax.mail 1.6.0
* Updated to ph-commons 9.0.0
* Added HTTP Referrer-Policy header support
* Extracted `ph-sitemap` from `ph-web`
* Added new sub-project `ph-xservlet` to contain an extended Servlet framework
* `HttpClientFactory` supports customizable retry count 

v8.8.2 - 2017-07-04
* Made debug flag in certain `ResponseHandler*` implementations customizable
* `ServletHelper` caught Exception logging can now be enabled and disabled
* Custom `HostnameVerifier` in `HttpClientFactory`
* `HttpDebugger` has an `afterRequest` method now 

v8.8.1 - 2017-05-29
* Improved exception handling in HTTP client helper

v8.8.0 - 2017-05-10
* New HTTP servlet class hierarchy for better separation of concerns
* Started new Servlet base infrastructure
* Added possibility to disable DNS client caching in `HttpClient`

v8.7.4 - 2017-03-29
* Improved PAC support to also handle IP6 addresses and `dnsResolveEx`
* Updated to ph-commons 8.6.3
* Updated to ph-schedule 3.6.1

v8.7.3 - 2017-03-02
* API extensions
* Added package `com.helger.servlet.logging` based on https://github.com/librucha/servlet-logging-filter

v8.7.2 - 2017-01-18
* Request multipart parsing for uploaded files is now limited to MIME type "multipart/form-data"

v8.7.1 - 2016-12-21
* API extensions
* Logging and JavaDoc improvements

v8.7.0 - 2016-12-12
* Binds to ph-commons 8.5.6
* Extracted new subprojects `ph-servlet` and `ph-useragent`

v8.6.3 - 2016-11-11
* Binds to ph-commons 8.5.3
* Work around some Tomcat/Jetty exceptions

v8.6.2 - 2016-09-25
* Added possibility to disable URL encoding (putting SESSION ID in URL) with WebSettings

v8.6.1 - 2016-09-09
* Binds to ph-commons 8.5.x

v8.6.0 - 2016-08-21
* Binds to ph-commons 8.4.x

v8.5.0 - 2016-07-26
* Binds to ph-commons 8.3.x

---

My personal [Coding Styleguide](https://github.com/phax/meta/blob/master/CodingStyleguide.md) |
It is appreciated if you star the GitHub project if you like it.
