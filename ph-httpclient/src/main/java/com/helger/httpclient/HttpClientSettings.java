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

import java.security.GeneralSecurityException;
import java.time.Duration;

import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;

import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.misc.ChangeNextMajorRelease;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.CGlobal;
import com.helger.base.clone.ICloneable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.http.security.HostnameVerifierVerifyAll;
import com.helger.http.security.TrustManagerTrustAll;
import com.helger.http.tls.ETLSVersion;
import com.helger.http.tls.ITLSConfigurationMode;
import com.helger.http.tls.TLSConfigurationMode;
import com.helger.security.revocation.CertificateRevocationCheckerDefaults;
import com.helger.security.revocation.ERevocationCheckMode;

/**
 * All the easily configurable settings for an {@link HttpClientFactory}
 *
 * @author Philip Helger
 * @since 9.1.8
 */
@NotThreadSafe
@ChangeNextMajorRelease ("Use IGenericImplTrait for the fluent setters")
public class HttpClientSettings implements IHttpClientSettings, ICloneable <HttpClientSettings>
{
  /**
   * Default configuration modes uses TLS 1.3 and TLS 1.2 and no specific cipher suites
   */
  public static final ITLSConfigurationMode DEFAULT_TLS_CONFIG_MODE = new TLSConfigurationMode (new ETLSVersion [] { ETLSVersion.TLS_13,
                                                                                                                     ETLSVersion.TLS_12 },
                                                                                                CGlobal.EMPTY_STRING_ARRAY);
  public static final boolean DEFAULT_USE_SYSTEM_PROPERTIES = false;
  public static final boolean DEFAULT_USE_DNS_CACHE = true;
  public static final int DEFAULT_RETRY_COUNT = 0;
  public static final Duration DEFAULT_RETRY_INTERVAL = Duration.ofSeconds (1);
  public static final boolean DEFAULT_RETRY_ALWAYS = false;
  public static final boolean DEFAULT_DISABLE_AUTOMATIC_RETRIES = false;
  public static final Timeout DEFAULT_CONNECTION_REQUEST_TIMEOUT = Timeout.ofSeconds (5);
  public static final Timeout DEFAULT_CONNECT_TIMEOUT = Timeout.ofSeconds (5);
  public static final Timeout DEFAULT_RESPONSE_TIMEOUT = Timeout.ofSeconds (10);
  public static final boolean DEFAULT_FOLLOW_REDIRECTS = true;
  public static final boolean DEFAULT_USE_KEEP_ALIVE = true;
  // Default from Apache HttpClient since v5.4
  public static final boolean DEFAULT_PROTOCOL_UPGRADE_ENABLED = true;
  // Set default to none for backwards compatibility to pre 11.3.0
  @ChangeNextMajorRelease ("Set default to CertificateRevocationCheckerDefaults.getRevocationCheckMode and remove constant")
  public static final ERevocationCheckMode DEFAULT_REVOCATION_CHECK_MODE = ERevocationCheckMode.NONE;
  /**
   * @deprecated Not used anymore. The default is taken from
   *             {@link CertificateRevocationCheckerDefaults#isAllowSoftFail()}.
   */
  @Deprecated (forRemoval = true, since = "11.4.0")
  public static final boolean DEFAULT_REVOCATION_CHECK_SOFT_FAIL = false;
  public static final boolean DEFAULT_EVICT_EXPIRED_CONNECTIONS = false;
  /**
   * Cookie management is enabled by default for backwards compatibility.
   *
   * @since 11.6.0
   */
  public static final boolean DEFAULT_COOKIE_MANAGEMENT_ENABLED = true;

  private final boolean m_bUseSystemProperties = DEFAULT_USE_SYSTEM_PROPERTIES;
  private boolean m_bUseDNSClientCache = DEFAULT_USE_DNS_CACHE;

  private SSLContext m_aSSLContext;
  private ITLSConfigurationMode m_aTLSConfigurationMode;
  private HostnameVerifier m_aHostnameVerifier;

  // A proxy for all URLs
  private final HttpProxySettings m_aGeneralProxy = new HttpProxySettings ();
  // A proxy only for "http" URLs
  private final HttpProxySettings m_aHttpProxy = new HttpProxySettings ();
  // A proxy only for "https" URLs
  private final HttpProxySettings m_aHttpsProxy = new HttpProxySettings ();

  private int m_nRetryCount = DEFAULT_RETRY_COUNT;
  private Duration m_aRetryInterval = DEFAULT_RETRY_INTERVAL;
  private boolean m_bRetryAlways = DEFAULT_RETRY_ALWAYS;
  private boolean m_bDisableAutomaticRetries = DEFAULT_DISABLE_AUTOMATIC_RETRIES;

  private Timeout m_aConnectionRequestTimeout = DEFAULT_CONNECTION_REQUEST_TIMEOUT;
  private Timeout m_aConnectTimeout = DEFAULT_CONNECT_TIMEOUT;
  private Timeout m_aResponseTimeout = DEFAULT_RESPONSE_TIMEOUT;

  private String m_sUserAgent;
  private boolean m_bFollowRedirects = DEFAULT_FOLLOW_REDIRECTS;
  private boolean m_bUseKeepAlive = DEFAULT_USE_KEEP_ALIVE;
  private boolean m_bProtocolUpgradeEnabled = DEFAULT_PROTOCOL_UPGRADE_ENABLED;
  private ERevocationCheckMode m_eRevocationCheckMode = DEFAULT_REVOCATION_CHECK_MODE;
  private boolean m_bRevocationCheckSoftFail = CertificateRevocationCheckerDefaults.isAllowSoftFail ();
  private Duration m_aValidateAfterInactivity;
  private Duration m_aEvictIdleConnectionsAfter;
  private boolean m_bEvictExpiredConnections = DEFAULT_EVICT_EXPIRED_CONNECTIONS;
  private boolean m_bCookieManagementEnabled = DEFAULT_COOKIE_MANAGEMENT_ENABLED;

  /**
   * Default constructor.
   */
  public HttpClientSettings ()
  {}

  /**
   * "Copy" constructor.
   *
   * @param aSource
   *        The source settings to copy from. May not be <code>null</code>.
   */
  public HttpClientSettings (@NonNull final IHttpClientSettings aSource)
  {
    setAllFrom (aSource);
  }

  /**
   * Apply all settings from the provided HTTP client settings
   *
   * @param aSource
   *        The source settings to copy from. May not be <code>null</code>.
   * @return this for chaining.
   */
  @NonNull
  @SuppressWarnings ("removal")
  public final HttpClientSettings setAllFrom (@NonNull final IHttpClientSettings aSource)
  {
    ValueEnforcer.notNull (aSource, "Source");
    setUseDNSClientCache (aSource.isUseDNSClientCache ());
    setSSLContext (aSource.getSSLContext ());
    setTLSConfigurationMode (aSource.getTLSConfigurationMode ());
    setHostnameVerifier (aSource.getHostnameVerifier ());
    getGeneralProxy ().setAllFrom (aSource.getGeneralProxy ());
    getHttpProxy ().setAllFrom (aSource.getHttpProxy ());
    getHttpsProxy ().setAllFrom (aSource.getHttpsProxy ());
    setRetryCount (aSource.getRetryCount ());
    setRetryInterval (aSource.getRetryInterval ());
    setRetryAlways (aSource.isRetryAlways ());
    setDisableAutomaticRetries (aSource.isDisableAutomaticRetries ());
    setConnectionRequestTimeout (aSource.getConnectionRequestTimeout ());
    setConnectTimeout (aSource.getConnectTimeout ());
    setResponseTimeout (aSource.getResponseTimeout ());
    setUserAgent (aSource.getUserAgent ());
    setFollowRedirects (aSource.isFollowRedirects ());
    setUseKeepAlive (aSource.isUseKeepAlive ());
    setProtocolUpgradeEnabled (aSource.isProtocolUpgradeEnabled ());
    setRevocationCheckMode (aSource.getRevocationCheckMode ());
    setRevocationCheckSoftFail (aSource.isRevocationCheckSoftFail ());
    setValidateAfterInactivity (aSource.getValidateAfterInactivity ());
    setEvictIdleConnectionsAfter (aSource.getEvictIdleConnectionsAfter ());
    setEvictExpiredConnections (aSource.isEvictExpiredConnections ());
    setCookieManagementEnabled (aSource.isCookieManagementEnabled ());
    return this;
  }

  /**
   * @return <code>true</code> if DNS client caching is enabled (default), <code>false</code> if it
   *         is disabled.
   */
  public final boolean isUseDNSClientCache ()
  {
    return m_bUseDNSClientCache;
  }

  /**
   * Enable or disable DNS client caching. By default caching is enabled.
   *
   * @param bUseDNSClientCache
   *        <code>true</code> to use DNS caching, <code>false</code> to disable it.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setUseDNSClientCache (final boolean bUseDNSClientCache)
  {
    m_bUseDNSClientCache = bUseDNSClientCache;
    return this;
  }

  /**
   * Create a custom SSLContext to use for the SSL Socket factory.
   *
   * @return <code>null</code> if no custom context is present.
   */
  @Nullable
  public final SSLContext getSSLContext ()
  {
    return m_aSSLContext;
  }

  /**
   * Set the SSL Context to be used. By default no SSL context is present.
   *
   * @param aSSLContext
   *        The SSL context to be used. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setSSLContext (@Nullable final SSLContext aSSLContext)
  {
    m_aSSLContext = aSSLContext;
    return this;
  }

  /**
   * Attention: INSECURE METHOD!<br>
   * Set the a special TLS/SSL Context that does not expect any specific server certificate. To be
   * totally loose, you should also set a hostname verifier that accepts all host names.
   *
   * @return this for chaining
   * @throws GeneralSecurityException
   *         In case TLS initialization fails
   */
  @NonNull
  public final HttpClientSettings setSSLContextTrustAll () throws GeneralSecurityException
  {
    final SSLContext aSSLContext = SSLContext.getInstance ("TLS");
    aSSLContext.init (null, new TrustManager [] { new TrustManagerTrustAll (false) }, null);
    return setSSLContext (aSSLContext);
  }

  /**
   * @return The current hostname verifier to be used. Default to <code>null</code>.
   */
  @Nullable
  public final HostnameVerifier getHostnameVerifier ()
  {
    return m_aHostnameVerifier;
  }

  /**
   * Set the hostname verifier to be used.
   *
   * @param aHostnameVerifier
   *        Verifier to be used. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setHostnameVerifier (@Nullable final HostnameVerifier aHostnameVerifier)
  {
    m_aHostnameVerifier = aHostnameVerifier;
    return this;
  }

  /**
   * Attention: INSECURE METHOD!<br>
   * Set a hostname verifier that trusts all host names.
   *
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setHostnameVerifierVerifyAll ()
  {
    return setHostnameVerifier (new HostnameVerifierVerifyAll (false));
  }

  /**
   * @return The TLS configuration mode to be used. <code>null</code> means to use the default
   *         settings without specific cipher suites.
   */
  @Nullable
  public final ITLSConfigurationMode getTLSConfigurationMode ()
  {
    return m_aTLSConfigurationMode;
  }

  /**
   * Set the TLS configuration mode to use.
   *
   * @param aTLSConfigurationMode
   *        The configuration mode to use. <code>null</code> means use system default.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setTLSConfigurationMode (@Nullable final ITLSConfigurationMode aTLSConfigurationMode)
  {
    m_aTLSConfigurationMode = aTLSConfigurationMode;
    return this;
  }

  @NonNull
  public final HttpProxySettings getGeneralProxy ()
  {
    return m_aGeneralProxy;
  }

  @NonNull
  public final HttpProxySettings getHttpProxy ()
  {
    return m_aHttpProxy;
  }

  @NonNull
  public final HttpProxySettings getHttpsProxy ()
  {
    return m_aHttpsProxy;
  }

  /**
   * @return The number of retries. Defaults to {@link #DEFAULT_RETRY_COUNT}.
   */
  @Nonnegative
  public final int getRetryCount ()
  {
    return m_nRetryCount;
  }

  /**
   * Set the number of internal retries.
   *
   * @param nRetries
   *        Retries to use. Must be &ge; 0.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setRetryCount (@Nonnegative final int nRetries)
  {
    ValueEnforcer.isGE0 (nRetries, "Retries");
    m_nRetryCount = nRetries;
    return this;
  }

  @NonNull
  public final Duration getRetryInterval ()
  {
    return m_aRetryInterval;
  }

  @NonNull
  public final TimeValue getRetryIntervalAsTimeValue ()
  {
    return TimeValue.ofMilliseconds (m_aRetryInterval.toMillis ());
  }

  /**
   * Set the retry interval to use.
   *
   * @param aRetryInterval
   *        Retry interval to use. Must not be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setRetryInterval (@NonNull final Duration aRetryInterval)
  {
    ValueEnforcer.notNull (aRetryInterval, "RetryInterval");
    m_aRetryInterval = aRetryInterval;
    return this;
  }

  public final boolean isRetryAlways ()
  {
    return m_bRetryAlways;
  }

  /**
   * Enable or disable to retry always. By default non-idempotent requests are not retried.
   *
   * @param bRetryAlways
   *        <code>true</code> to retry always
   * @return this for chaining
   * @since 9.7.1
   */
  @NonNull
  public final HttpClientSettings setRetryAlways (final boolean bRetryAlways)
  {
    m_bRetryAlways = bRetryAlways;
    return this;
  }

  public final boolean isDisableAutomaticRetries ()
  {
    return m_bDisableAutomaticRetries;
  }

  /**
   * Enable or disable all automatic retries of Apache HttpClient. If no retries are configured
   * (retry count 0), Apache HttpClient still uses its default retry strategy (one retry, e.g. for
   * HTTP status codes 429 and 503). Disabling it is useful, if retries are handled on a higher
   * level. If this is enabled, the retry count is ignored.
   *
   * @param bDisableAutomaticRetries
   *        <code>true</code> to disable all automatic retries, <code>false</code> to keep them.
   * @return this for chaining
   * @since 11.5.0
   */
  @NonNull
  public final HttpClientSettings setDisableAutomaticRetries (final boolean bDisableAutomaticRetries)
  {
    m_bDisableAutomaticRetries = bDisableAutomaticRetries;
    return this;
  }

  @NonNull
  public final Timeout getConnectionRequestTimeout ()
  {
    return m_aConnectionRequestTimeout;
  }

  /**
   * Set the connection request timeout to use.
   *
   * @param aConnectionRequestTimeout
   *        Timeout to be used. May not be <code>null</code>.
   * @return this for chaining.
   */
  @NonNull
  public final HttpClientSettings setConnectionRequestTimeout (@NonNull final Timeout aConnectionRequestTimeout)
  {
    ValueEnforcer.notNull (aConnectionRequestTimeout, "ConnectionRequestTimeout");
    m_aConnectionRequestTimeout = aConnectionRequestTimeout;
    return this;
  }

  @NonNull
  public final Timeout getConnectTimeout ()
  {
    return m_aConnectTimeout;
  }

  /**
   * Set the connect timeout to use.
   *
   * @param aConnectTimeout
   *        Timeout to be used. May not be <code>null</code>.
   * @return this for chaining.
   */
  @NonNull
  public final HttpClientSettings setConnectTimeout (@NonNull final Timeout aConnectTimeout)
  {
    ValueEnforcer.notNull (aConnectTimeout, "ConnectTimeout");
    m_aConnectTimeout = aConnectTimeout;
    return this;
  }

  @NonNull
  public final Timeout getResponseTimeout ()
  {
    return m_aResponseTimeout;
  }

  /**
   * Set the read/socket/request timeout to use.
   *
   * @param aResponseTimeout
   *        Timeout to be used. May not be <code>null</code>.
   * @return this for chaining.
   */
  @NonNull
  public final HttpClientSettings setResponseTimeout (@NonNull final Timeout aResponseTimeout)
  {
    ValueEnforcer.notNull (aResponseTimeout, "SocketTimeout");
    m_aResponseTimeout = aResponseTimeout;
    return this;
  }

  @Nullable
  public final String getUserAgent ()
  {
    return m_sUserAgent;
  }

  /**
   * Set the optional user agent to be used. This is "just" a special HTTP header.
   *
   * @param sUserAgent
   *        The user agent to be used. May be <code>null</code>.
   * @return this for chaining
   * @since 9.1.9
   */
  @NonNull
  public final HttpClientSettings setUserAgent (@Nullable final String sUserAgent)
  {
    m_sUserAgent = sUserAgent;
    return this;
  }

  public final boolean isFollowRedirects ()
  {
    return m_bFollowRedirects;
  }

  /**
   * Enable or disable if HTTP redirects (HTTP status code 3xx) should be followed or not.
   *
   * @param bFollowRedirects
   *        <code>true</code> to follow redirects, <code>false</code> if not.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setFollowRedirects (final boolean bFollowRedirects)
  {
    m_bFollowRedirects = bFollowRedirects;
    return this;
  }

  public final boolean isUseKeepAlive ()
  {
    return m_bUseKeepAlive;
  }

  /**
   * Enable or disable if use of the HTTP Connection "Keep-alive".
   *
   * @param bUseKeepAlive
   *        <code>true</code> to use keep-alive, <code>false</code> if not.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setUseKeepAlive (final boolean bUseKeepAlive)
  {
    m_bUseKeepAlive = bUseKeepAlive;
    return this;
  }

  public final boolean isProtocolUpgradeEnabled ()
  {
    return m_bProtocolUpgradeEnabled;
  }

  /**
   * Determines whether the client server should automatically attempt to upgrade to a safer or a
   * newer version of the protocol, whenever possible.
   *
   * @param bProtocolUpgradeEnabled
   *        <code>true</code> to enable protocol upgrade, <code>false</code> to disable it.
   * @return this for chaining
   */
  @NonNull
  public final HttpClientSettings setProtocolUpgradeEnabled (final boolean bProtocolUpgradeEnabled)
  {
    m_bProtocolUpgradeEnabled = bProtocolUpgradeEnabled;
    return this;
  }

  @NonNull
  public final ERevocationCheckMode getRevocationCheckMode ()
  {
    return m_eRevocationCheckMode;
  }

  /**
   * Set the certificate revocation check mode to use during TLS handshake. By default no revocation
   * checking is performed.
   *
   * @param eRevocationCheckMode
   *        The revocation check mode to use. May not be <code>null</code>.
   * @return this for chaining
   * @since 11.3.0
   */
  @NonNull
  public final HttpClientSettings setRevocationCheckMode (@NonNull final ERevocationCheckMode eRevocationCheckMode)
  {
    ValueEnforcer.notNull (eRevocationCheckMode, "RevocationCheckMode");
    m_eRevocationCheckMode = eRevocationCheckMode;
    return this;
  }

  public final boolean isRevocationCheckSoftFail ()
  {
    return m_bRevocationCheckSoftFail;
  }

  /**
   * Enable or disable soft-fail for certificate revocation checking. If enabled, the TLS handshake
   * will succeed even if CRL/OCSP endpoints cannot be reached.
   *
   * @param bRevocationCheckSoftFail
   *        <code>true</code> to soft-fail, <code>false</code> to hard-fail.
   * @return this for chaining
   * @since 11.3.0
   */
  @NonNull
  public final HttpClientSettings setRevocationCheckSoftFail (final boolean bRevocationCheckSoftFail)
  {
    m_bRevocationCheckSoftFail = bRevocationCheckSoftFail;
    return this;
  }

  @Nullable
  public final Duration getValidateAfterInactivity ()
  {
    return m_aValidateAfterInactivity;
  }

  @Nullable
  public final TimeValue getValidateAfterInactivityAsTimeValue ()
  {
    return m_aValidateAfterInactivity == null ? null
                                              : TimeValue.ofMilliseconds (m_aValidateAfterInactivity.toMillis ());
  }

  /**
   * Set the period of inactivity after which a pooled persistent connection is validated before it
   * is leased again. This helps to detect stale (half-closed) connections, that would otherwise
   * lead to a <code>NoHttpResponseException</code>.
   *
   * @param aValidateAfterInactivity
   *        The period to use. May be <code>null</code> to use the default of Apache HttpClient.
   * @return this for chaining
   * @since 11.5.0
   */
  @NonNull
  public final HttpClientSettings setValidateAfterInactivity (@Nullable final Duration aValidateAfterInactivity)
  {
    m_aValidateAfterInactivity = aValidateAfterInactivity;
    return this;
  }

  /**
   * @return The maximum idle time of a pooled connection. May be <code>null</code>.
   * @deprecated httpclient 5.7 deprecated the eviction of idle connections. Configure the
   *             connection keep-alive appropriately and use {@link #isEvictExpiredConnections()}
   *             instead.
   */
  @Nullable
  @Deprecated (forRemoval = true, since = "11.6.0")
  public final Duration getEvictIdleConnectionsAfter ()
  {
    return m_aEvictIdleConnectionsAfter;
  }

  /**
   * @return The maximum idle time of a pooled connection as a {@link TimeValue}. May be
   *         <code>null</code>.
   * @deprecated httpclient 5.7 deprecated the eviction of idle connections. Configure the
   *             connection keep-alive appropriately and use {@link #isEvictExpiredConnections()}
   *             instead.
   */
  @Nullable
  @Deprecated (forRemoval = true, since = "11.6.0")
  public final TimeValue getEvictIdleConnectionsAfterAsTimeValue ()
  {
    return m_aEvictIdleConnectionsAfter == null ? null
                                                : TimeValue.ofMilliseconds (m_aEvictIdleConnectionsAfter.toMillis ());
  }

  /**
   * Set the maximum time a pooled connection may stay idle before a background thread evicts it.
   * Note: the background thread is only started, if the connection manager is not wrapped for
   * debugging purposes.
   *
   * @param aEvictIdleConnectionsAfter
   *        The maximum idle time. May be <code>null</code> to disable the eviction of idle
   *        connections.
   * @return this for chaining
   * @since 11.5.0
   * @deprecated httpclient 5.7 deprecated the eviction of idle connections. Configure the
   *             connection keep-alive appropriately and use
   *             {@link #setEvictExpiredConnections(boolean)} instead. Since 11.6.0 a non-
   *             <code>null</code> value only enables the eviction of expired connections, the idle
   *             time itself is ignored.
   */
  @NonNull
  @Deprecated (forRemoval = true, since = "11.6.0")
  public final HttpClientSettings setEvictIdleConnectionsAfter (@Nullable final Duration aEvictIdleConnectionsAfter)
  {
    m_aEvictIdleConnectionsAfter = aEvictIdleConnectionsAfter;
    return this;
  }

  public final boolean isEvictExpiredConnections ()
  {
    return m_bEvictExpiredConnections;
  }

  /**
   * Enable or disable the eviction of expired pooled connections by a background thread. Note: the
   * background thread is only started, if the connection manager is not wrapped for debugging
   * purposes.
   *
   * @param bEvictExpiredConnections
   *        <code>true</code> to evict expired connections, <code>false</code> if not.
   * @return this for chaining
   * @since 11.5.0
   */
  @NonNull
  public final HttpClientSettings setEvictExpiredConnections (final boolean bEvictExpiredConnections)
  {
    m_bEvictExpiredConnections = bEvictExpiredConnections;
    return this;
  }

  public final boolean isCookieManagementEnabled ()
  {
    return m_bCookieManagementEnabled;
  }

  /**
   * Enable or disable the cookie management. If enabled, cookies received in HTTP responses are
   * stored for the lifetime of the HTTP client and sent back on subsequent requests. If disabled,
   * received cookies are ignored and no cookies are sent. Disabling it is recommended for clients
   * talking to stateless services, because a long living HTTP client would otherwise keep sending
   * outdated cookies.
   *
   * @param bCookieManagementEnabled
   *        <code>true</code> to enable cookie management, <code>false</code> to disable it.
   * @return this for chaining
   * @since 11.6.0
   */
  @NonNull
  public final HttpClientSettings setCookieManagementEnabled (final boolean bCookieManagementEnabled)
  {
    m_bCookieManagementEnabled = bCookieManagementEnabled;
    return this;
  }

  @NonNull
  @ReturnsMutableCopy
  public HttpClientSettings getClone ()
  {
    return new HttpClientSettings (this);
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("UseSystemProperties", m_bUseSystemProperties)
                                       .append ("UseDNSClientCache", m_bUseDNSClientCache)
                                       .append ("SSLContext", m_aSSLContext)
                                       .append ("TLSConfigurationMode", m_aTLSConfigurationMode)
                                       .append ("HostnameVerifier", m_aHostnameVerifier)
                                       .append ("GeneralProxy", m_aGeneralProxy)
                                       .append ("HttpProxy", m_aHttpProxy)
                                       .append ("HttpsProxy", m_aHttpsProxy)
                                       .append ("RetryCount", m_nRetryCount)
                                       .append ("RetryInterval", m_aRetryInterval)
                                       .append ("RetryAlways", m_bRetryAlways)
                                       .append ("DisableAutomaticRetries", m_bDisableAutomaticRetries)
                                       .append ("ConnectionRequestTimeout", m_aConnectionRequestTimeout)
                                       .append ("ConnectionTimeout", m_aConnectTimeout)
                                       .append ("ResponseTimeout", m_aResponseTimeout)
                                       .append ("UserAgent", m_sUserAgent)
                                       .append ("FollowRedirects", m_bFollowRedirects)
                                       .append ("UseKeepAlive", m_bUseKeepAlive)
                                       .append ("ProtocolUpgradeEnabled", m_bProtocolUpgradeEnabled)
                                       .append ("RevocationCheckMode", m_eRevocationCheckMode)
                                       .append ("RevocationCheckSoftFail", m_bRevocationCheckSoftFail)
                                       .append ("ValidateAfterInactivity", m_aValidateAfterInactivity)
                                       .append ("EvictIdleConnectionsAfter", m_aEvictIdleConnectionsAfter)
                                       .append ("EvictExpiredConnections", m_bEvictExpiredConnections)
                                       .append ("CookieManagementEnabled", m_bCookieManagementEnabled)
                                       .getToString ();
  }
}
