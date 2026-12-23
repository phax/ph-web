/*
 * Copyright (C) 2016-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.httpclient;

import java.time.Duration;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;

import org.apache.hc.core5.util.Timeout;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.base.string.StringHelper;
import com.helger.http.tls.ITLSConfigurationMode;
import com.helger.security.revocation.ERevocationCheckMode;

/**
 * Read-only interface for {@link HttpClientSettings}
 *
 * @author Philip Helger
 * @since 9.1.8
 */
public interface IHttpClientSettings
{
  /**
   * @return <code>true</code> if DNS client caching is enabled (default), <code>false</code> if it
   *         is disabled.
   */
  boolean isUseDNSClientCache ();

  /**
   * Create a custom SSLContext to use for the SSL Socket factory.
   *
   * @return <code>null</code> if no custom context is present.
   */
  @Nullable
  SSLContext getSSLContext ();

  /**
   * @return The current hostname verifier to be used. Default to <code>null</code>.
   */
  @Nullable
  HostnameVerifier getHostnameVerifier ();

  /**
   * @return The TLS configuration mode to be used. <code>null</code> means to use the default
   *         settings without specific cipher suites.
   */
  @Nullable
  ITLSConfigurationMode getTLSConfigurationMode ();

  /**
   * @return The general HTTP proxy settings to be used. These settings apply to any protocol,
   *         except they are overridden in the more specific "http" and "https" proxy settings.
   *         Never <code>null</code>.
   * @see #getHttpProxy()
   * @see #getHttpsProxy()
   * @since 10.5.0
   */
  @NonNull
  IHttpProxySettings getGeneralProxy ();

  /**
   * @return The HTTP proxy settings to be used exclusively for the "http" protocol. Never
   *         <code>null</code>.
   * @see #getGeneralProxy()
   * @see #getHttpsProxy()
   * @since 10.5.0
   */
  @NonNull
  IHttpProxySettings getHttpProxy ();

  /**
   * @return The HTTP proxy settings to be used exclusively for the "https" protocol. Never
   *         <code>null</code>.
   * @see #getGeneralProxy()
   * @see #getHttpProxy()
   * @since 10.5.0
   */
  @NonNull
  IHttpProxySettings getHttpsProxy ();

  /**
   * @return The number of retries. Defaults to none.
   */
  @Nonnegative
  int getRetryCount ();

  /**
   * @return <code>true</code> if retries are enabled, <code>false</code> if not.
   */
  default boolean hasRetries ()
  {
    return getRetryCount () > 0;
  }

  /**
   * @return The retry interval (the duration after which a retry is performed). Never
   *         <code>null</code>.
   */
  @NonNull
  Duration getRetryInterval ();

  /**
   * @return <code>true</code> if retries should also be performed for non-idempotent requests.
   * @since 9.7.1
   */
  boolean isRetryAlways ();

  /**
   * @return <code>true</code> if all automatic retries of Apache HttpClient are disabled. This is
   *         relevant, because if no retries are configured (retry count 0), Apache HttpClient
   *         still uses its default retry strategy (one retry, e.g. for HTTP status codes 429 and
   *         503). <code>false</code> to keep that behaviour.
   * @since 11.5.0
   */
  boolean isDisableAutomaticRetries ();

  /**
   * @return The connection request timeout in milliseconds. A value of 0 means "indefinite". Never
   *         <code>null</code>.
   */
  @NonNull
  Timeout getConnectionRequestTimeout ();

  /**
   * @return The connect timeout. Never <code>null</code>.
   */
  @NonNull
  Timeout getConnectTimeout ();

  /**
   * @return The response/read/request/socket timeout. Never <code>null</code>.
   */
  @NonNull
  Timeout getResponseTimeout ();

  /**
   * @return The user agent header to be send. May be <code>null</code>.
   * @since 9.1.9
   */
  @Nullable
  String getUserAgent ();

  /**
   * @return <code>true</code> if a user agent is defined, <code>false</code> if not.
   * @since 9.1.9
   */
  default boolean hasUserAgent ()
  {
    return StringHelper.isNotEmpty (getUserAgent ());
  }

  /**
   * @return <code>true</code> if HTTP redirects (status codes 3xx) should be followed,
   *         <code>false</code> if not.
   * @since 9.1.9
   */
  boolean isFollowRedirects ();

  /**
   * @return <code>true</code> if the HTTP Connection "Keep-Alive" should be used,
   *         <code>false</code> if not.
   * @since 9.6.1
   */
  boolean isUseKeepAlive ();

  /**
   * @return <code>true</code> if a protocol upgrade e.g. from http to https should be done
   *         automatically or not. Since Apache HttpClient 5.4 this became the default.
   * @since 10.5.0
   */
  boolean isProtocolUpgradeEnabled ();

  /**
   * @return The certificate revocation check mode to use during TLS handshake. Never
   *         <code>null</code>. Default is {@link ERevocationCheckMode#NONE}.
   * @since 11.3.0
   */
  @NonNull
  ERevocationCheckMode getRevocationCheckMode ();

  /**
   * @return <code>true</code> if the revocation check should soft-fail (i.e. continue on network
   *         errors when contacting CRL/OCSP endpoints), <code>false</code> for hard failure.
   * @since 11.3.0
   */
  boolean isRevocationCheckSoftFail ();

  /**
   * @return The period of inactivity after which a pooled persistent connection is validated before
   *         it is leased again. This helps to detect stale (half-closed) connections. May be
   *         <code>null</code> to use the default of Apache HttpClient.
   * @since 11.5.0
   */
  @Nullable
  Duration getValidateAfterInactivity ();

  /**
   * @return The maximum time a pooled connection may stay idle before a background thread evicts
   *         it. May be <code>null</code> to disable the eviction of idle connections.
   * @since 11.5.0
   * @deprecated httpclient 5.7 deprecated the eviction of idle connections. Configure the
   *             connection keep-alive appropriately and use {@link #isEvictExpiredConnections()}
   *             instead. Since 11.6.0 a non-<code>null</code> value only enables the eviction of
   *             expired connections, the idle time itself is ignored.
   */
  @Nullable
  @Deprecated (forRemoval = true, since = "11.6.0")
  Duration getEvictIdleConnectionsAfter ();

  /**
   * @return <code>true</code> if a background thread should evict expired pooled connections,
   *         <code>false</code> if not.
   * @since 11.5.0
   */
  boolean isEvictExpiredConnections ();

  /**
   * @return <code>true</code> if cookies received in HTTP responses are stored and sent back on
   *         subsequent requests, <code>false</code> if cookies are ignored. The default
   *         implementation returns {@link HttpClientSettings#DEFAULT_COOKIE_MANAGEMENT_ENABLED}.
   * @since 11.6.0
   */
  default boolean isCookieManagementEnabled ()
  {
    return HttpClientSettings.DEFAULT_COOKIE_MANAGEMENT_ENABLED;
  }
}
