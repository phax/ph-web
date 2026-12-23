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

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertPathBuilder;
import java.security.cert.PKIXBuilderParameters;
import java.security.cert.PKIXRevocationChecker;
import java.security.cert.X509CertSelector;
import java.util.EnumSet;
import java.util.concurrent.Future;
import java.util.function.Function;

import javax.net.ssl.CertPathTrustManagerParameters;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.HttpRequestRetryStrategy;
import org.apache.hc.client5.http.HttpRoute;
import org.apache.hc.client5.http.SchemePortResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.CredentialsProvider;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.cookie.StandardCookieSpec;
import org.apache.hc.client5.http.impl.DefaultClientConnectionReuseStrategy;
import org.apache.hc.client5.http.impl.DefaultSchemePortResolver;
import org.apache.hc.client5.http.impl.async.HttpAsyncClientBuilder;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.HttpClientBuilder;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManager;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManager;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManagerBuilder;
import org.apache.hc.client5.http.impl.routing.DefaultProxyRoutePlanner;
import org.apache.hc.client5.http.impl.routing.DefaultRoutePlanner;
import org.apache.hc.client5.http.io.ConnectionEndpoint;
import org.apache.hc.client5.http.io.HttpClientConnectionManager;
import org.apache.hc.client5.http.io.LeaseRequest;
import org.apache.hc.client5.http.nio.AsyncClientConnectionManager;
import org.apache.hc.client5.http.nio.AsyncConnectionEndpoint;
import org.apache.hc.client5.http.protocol.RequestAddCookies;
import org.apache.hc.client5.http.routing.HttpRoutePlanner;
import org.apache.hc.client5.http.ssl.DefaultClientTlsStrategy;
import org.apache.hc.client5.http.ssl.HttpsSupport;
import org.apache.hc.client5.http.ssl.TlsSocketStrategy;
import org.apache.hc.core5.concurrent.FutureCallback;
import org.apache.hc.core5.http.ConnectionReuseStrategy;
import org.apache.hc.core5.http.HttpException;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.URIScheme;
import org.apache.hc.core5.http.io.SocketConfig;
import org.apache.hc.core5.http.nio.ssl.TlsStrategy;
import org.apache.hc.core5.http.protocol.HttpContext;
import org.apache.hc.core5.io.CloseMode;
import org.apache.hc.core5.reactor.ConnectionInitiator;
import org.apache.hc.core5.reactor.ssl.SSLBufferMode;
import org.apache.hc.core5.ssl.SSLContexts;
import org.apache.hc.core5.ssl.SSLInitializationException;
import org.apache.hc.core5.util.TimeValue;
import org.apache.hc.core5.util.Timeout;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.id.factory.GlobalIDFactory;
import com.helger.base.state.EChange;
import com.helger.base.state.EHandled;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.ICommonsSet;
import com.helger.http.tls.ITLSConfigurationMode;
import com.helger.httpclient.security.CapturingTlsSocketStrategy;
import com.helger.security.revocation.ERevocationCheckMode;

/**
 * A factory for creating {@link CloseableHttpClient} that is e.g. to be used in the
 * {@link HttpClientManager}.
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class HttpClientFactory implements IHttpClientProvider
{
  private static final class MyDebugClientConnectionMgr implements HttpClientConnectionManager
  {
    private final PoolingHttpClientConnectionManager m_aConnMgr;
    private final String m_sPrefix;

    private MyDebugClientConnectionMgr (final PoolingHttpClientConnectionManager aConnMgr, final String sPrefix)
    {
      m_aConnMgr = aConnMgr;
      m_sPrefix = sPrefix;
    }

    public void close (final CloseMode closeMode)
    {
      LOGGER.info (m_sPrefix + "close(" + closeMode + ")");
      m_aConnMgr.close (closeMode);
    }

    public void close () throws IOException
    {
      LOGGER.info (m_sPrefix + "close()");
      m_aConnMgr.close ();
    }

    public LeaseRequest lease (final String id, final HttpRoute route, final Timeout requestTimeout, final Object state)
    {
      LOGGER.info (m_sPrefix + "lease(" + id + ", " + route + ", " + requestTimeout + ", " + state + ")");
      return m_aConnMgr.lease (id, route, requestTimeout, state);
    }

    public void connect (final ConnectionEndpoint endpoint,
                         final TimeValue connectTimeout,
                         final HttpContext context) throws IOException
    {
      LOGGER.info (m_sPrefix + "connect(" + endpoint + ", " + connectTimeout + ", " + context + ")");
      m_aConnMgr.connect (endpoint, connectTimeout, context);
    }

    public void upgrade (final ConnectionEndpoint endpoint, final HttpContext context) throws IOException
    {
      LOGGER.info (m_sPrefix + "upgrade(" + endpoint + ", " + context + ")");
      m_aConnMgr.upgrade (endpoint, context);
    }

    public void release (final ConnectionEndpoint endpoint, final Object newState, final TimeValue validDuration)
    {
      LOGGER.info (m_sPrefix + "release(" + endpoint + ", " + newState + ", " + validDuration + ")");
      m_aConnMgr.release (endpoint, newState, validDuration);
    }
  }

  private static final class MyDebugAsyncClientConnectionMgr implements AsyncClientConnectionManager
  {
    private final PoolingAsyncClientConnectionManager m_aConnMgr;
    private final String m_sPrefix;

    private MyDebugAsyncClientConnectionMgr (final PoolingAsyncClientConnectionManager aConnMgr, final String sPrefix)
    {
      m_aConnMgr = aConnMgr;
      m_sPrefix = sPrefix;
    }

    public void close (final CloseMode closeMode)
    {
      LOGGER.info (m_sPrefix + "close(" + closeMode + ")");
      m_aConnMgr.close (closeMode);
    }

    public void close () throws IOException
    {
      LOGGER.info (m_sPrefix + "close()");
      m_aConnMgr.close ();
    }

    public Future <AsyncConnectionEndpoint> lease (final String id,
                                                   final HttpRoute route,
                                                   final Object state,
                                                   final Timeout requestTimeout,
                                                   final FutureCallback <AsyncConnectionEndpoint> callback)
    {
      LOGGER.info (m_sPrefix +
                   "lease(" +
                   id +
                   ", " +
                   route +
                   ", " +
                   state +
                   ", " +
                   requestTimeout +
                   ", " +
                   callback +
                   ")");
      return m_aConnMgr.lease (id, route, state, requestTimeout, callback);
    }

    public void release (final AsyncConnectionEndpoint endpoint, final Object newState, final TimeValue validDuration)
    {
      LOGGER.info (m_sPrefix + "release(" + endpoint + ", " + newState + ", " + validDuration + ")");
      m_aConnMgr.release (endpoint, newState, validDuration);
    }

    public Future <AsyncConnectionEndpoint> connect (final AsyncConnectionEndpoint endpoint,
                                                     final ConnectionInitiator connectionInitiator,
                                                     final Timeout connectTimeout,
                                                     final Object attachment,
                                                     final HttpContext context,
                                                     final FutureCallback <AsyncConnectionEndpoint> callback)
    {
      LOGGER.info (m_sPrefix +
                   "connect(" +
                   endpoint +
                   ", " +
                   connectionInitiator +
                   ", " +
                   connectTimeout +
                   ", " +
                   attachment +
                   ", " +
                   context +
                   ", " +
                   callback +
                   ")");
      return m_aConnMgr.connect (endpoint, connectionInitiator, connectTimeout, attachment, context, callback);
    }

    public void upgrade (final AsyncConnectionEndpoint endpoint, final Object attachment, final HttpContext context)
    {
      LOGGER.info (m_sPrefix + "upgrade(" + endpoint + ", " + attachment + ", " + context + ")");
      m_aConnMgr.upgrade (endpoint, attachment, context);
    }
  }

  /**
   * This class contains all the data that identifies the source of the system default trust store.
   * It is used as the key of the in-memory trust store cache, so that modifications of the
   * underlying file are detected.
   *
   * @author Philip Helger
   */
  @Immutable
  private static final class TrustStoreSource
  {
    private final Path m_aPath;
    private final String m_sType;
    private final String m_sPassword;
    private final long m_nLastModifiedMillis;
    private final long m_nSize;

    private TrustStoreSource (@NonNull final Path aPath,
                              @NonNull final String sType,
                              @NonNull final String sPassword,
                              final long nLastModifiedMillis,
                              final long nSize)
    {
      m_aPath = aPath;
      m_sType = sType;
      m_sPassword = sPassword;
      m_nLastModifiedMillis = nLastModifiedMillis;
      m_nSize = nSize;
    }

    /**
     * Load the trust store from this source.
     *
     * @return <code>null</code> if loading failed.
     */
    @Nullable
    private KeyStore _loadTrustStore ()
    {
      LOGGER.info ("Trying to load the system default trust store '" +
                   m_aPath.toString () +
                   "' of type '" +
                   m_sType +
                   "'");
      try
      {
        final KeyStore aKeyStore = KeyStore.getInstance (m_sType);
        try (final InputStream aIS = Files.newInputStream (m_aPath))
        {
          aKeyStore.load (aIS, m_sPassword.toCharArray ());
        }
        return aKeyStore;
      }
      catch (final GeneralSecurityException | IOException ex)
      {
        LOGGER.error ("Failed to load the system default trust store '" + m_aPath.toString () + "'", ex);
        return null;
      }
    }

    @Override
    public boolean equals (final Object o)
    {
      if (o == this)
        return true;
      if (o == null || !getClass ().equals (o.getClass ()))
        return false;
      final TrustStoreSource rhs = (TrustStoreSource) o;
      return m_aPath.equals (rhs.m_aPath) &&
             m_sType.equals (rhs.m_sType) &&
             m_sPassword.equals (rhs.m_sPassword) &&
             m_nLastModifiedMillis == rhs.m_nLastModifiedMillis &&
             m_nSize == rhs.m_nSize;
    }

    @Override
    public int hashCode ()
    {
      return new HashCodeGenerator (this).append (m_aPath)
                                         .append (m_sType)
                                         .append (m_sPassword)
                                         .append (m_nLastModifiedMillis)
                                         .append (m_nSize)
                                         .getHashCode ();
    }

    @Override
    public String toString ()
    {
      return new ToStringGenerator (null).append ("Path", m_aPath)
                                         .append ("Type", m_sType)
                                         .appendPassword ("Password")
                                         .append ("LastModifiedMillis", m_nLastModifiedMillis)
                                         .append ("Size", m_nSize)
                                         .getToString ();
    }
  }

  /** The default password of the JRE "cacerts" trust store */
  private static final String DEFAULT_TRUST_STORE_PASSWORD = "changeit";

  private static final Logger LOGGER = LoggerFactory.getLogger (HttpClientFactory.class);

  private static final SimpleReadWriteLock RW_LOCK = new SimpleReadWriteLock ();
  @GuardedBy ("RW_LOCK")
  private static TrustStoreSource s_aTrustStoreSource;
  @GuardedBy ("RW_LOCK")
  private static KeyStore s_aTrustStore;

  private final HttpClientSettings m_aSettings;

  /**
   * Default constructor.
   */
  public HttpClientFactory ()
  {
    this (new HttpClientSettings ());
  }

  /**
   * Constructor with explicit settings.
   *
   * @param aSettings
   *        The settings to be used. May not be <code>null</code>.
   */
  public HttpClientFactory (@NonNull final HttpClientSettings aSettings)
  {
    ValueEnforcer.notNull (aSettings, "Settings");
    m_aSettings = aSettings;
  }

  /**
   * @return The underlying HTTP client settings. Never <code>null</code>. Changes to the returned
   *         object impact this HTTP client factory.
   * @since 9.6.4
   */
  @NonNull
  public final HttpClientSettings httpClientSettings ()
  {
    return m_aSettings;
  }

  /**
   * Create the scheme to port resolver.
   *
   * @return Never <code>null</code>.
   * @since 9.1.1
   */
  @NonNull
  public SchemePortResolver createSchemePortResolver ()
  {
    return DefaultSchemePortResolver.INSTANCE;
  }

  /**
   * Determine the source of the system default trust store: the "javax.net.ssl.trustStore*" system
   * properties are preferred, with a fallback to the JRE "cacerts" file. Additionally the file
   * attributes are read, so that modifications of the underlying file can be detected. Reading the
   * file attributes is very cheap compared to loading the trust store.
   *
   * @return <code>null</code> if the file attributes of the trust store could not be read.
   */
  @Nullable
  private static TrustStoreSource _getCurrentTrustStoreSource ()
  {
    final Path aPath;
    final String sType;
    final String sPassword;

    // Try the "javax.net.ssl.trustStore" system property first
    final String sTrustStorePath = System.getProperty ("javax.net.ssl.trustStore");
    if (sTrustStorePath != null)
    {
      aPath = Path.of (sTrustStorePath);
      sType = System.getProperty ("javax.net.ssl.trustStoreType", KeyStore.getDefaultType ());
      sPassword = System.getProperty ("javax.net.ssl.trustStorePassword", DEFAULT_TRUST_STORE_PASSWORD);
    }
    else
    {
      // Fall back to the default JRE cacerts
      aPath = Path.of (System.getProperty ("java.home"), "lib", "security", "cacerts");
      sType = KeyStore.getDefaultType ();
      sPassword = DEFAULT_TRUST_STORE_PASSWORD;
    }

    try
    {
      final BasicFileAttributes aAttrs = Files.readAttributes (aPath, BasicFileAttributes.class);
      return new TrustStoreSource (aPath, sType, sPassword, aAttrs.lastModifiedTime ().toMillis (), aAttrs.size ());
    }
    catch (final IOException ex)
    {
      LOGGER.error ("Failed to read the file attributes of the system default trust store '" + aPath.toString () + "'",
                    ex);
      return null;
    }
  }

  /**
   * Load the system default trust store from the underlying source, ignoring any cached value. See
   * {@link #getSystemDefaultTrustStore()} for the cached version that should usually be preferred.
   *
   * @return <code>null</code> if the trust store could not be loaded.
   */
  @Nullable
  protected static KeyStore loadSystemDefaultTrustStore ()
  {
    final TrustStoreSource aSource = _getCurrentTrustStoreSource ();
    if (aSource == null)
      return null;
    return aSource._loadTrustStore ();
  }

  /**
   * Get the system default trust store. Because loading a trust store is a rather expensive
   * operation, and because the trust store rarely changes at runtime, the loaded trust store is
   * cached in memory. The cache is automatically invalidated, if the source of the trust store
   * (path, type, password, file modification date or file size) changes. Use
   * {@link #clearSystemDefaultTrustStoreCache()} to explicitly drop the cached trust store.<br>
   * Note: the returned trust store is shared between all callers and may therefore not be modified.
   *
   * @return <code>null</code> if the trust store could not be loaded.
   * @since 11.4.5
   */
  @Nullable
  public static KeyStore getSystemDefaultTrustStore ()
  {
    final TrustStoreSource aSource = _getCurrentTrustStoreSource ();
    if (aSource == null)
      return null;

    // Check if the cached trust store still matches the current source
    final KeyStore aCached = RW_LOCK.readLockedGet (() -> aSource.equals (s_aTrustStoreSource) ? s_aTrustStore : null);
    if (aCached != null)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Reusing the cached system default trust store " + aSource.toString ());
      return aCached;
    }

    return RW_LOCK.writeLockedGet (() -> {
      // Check again in write lock
      if (aSource.equals (s_aTrustStoreSource))
        return s_aTrustStore;

      final KeyStore aKeyStore = aSource._loadTrustStore ();
      // Don't cache load failures
      s_aTrustStoreSource = aKeyStore == null ? null : aSource;
      s_aTrustStore = aKeyStore;
      return aKeyStore;
    });
  }

  /**
   * Remove the cached system default trust store, so that the next call to
   * {@link #getSystemDefaultTrustStore()} loads it again from the underlying source.
   *
   * @return {@link EChange#CHANGED} if a cached trust store was removed, {@link EChange#UNCHANGED}
   *         if no trust store was cached. Never <code>null</code>.
   * @since 11.4.5
   */
  @NonNull
  public static EChange clearSystemDefaultTrustStoreCache ()
  {
    return RW_LOCK.writeLockedGet (() -> {
      if (s_aTrustStore == null)
        return EChange.UNCHANGED;

      s_aTrustStoreSource = null;
      s_aTrustStore = null;

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("The cached system default trust store was removed");
      return EChange.CHANGED;
    });
  }

  /**
   * Create an {@link SSLContext} that performs certificate revocation checking (CRL and/or OCSP)
   * during the TLS handshake using the JSSE PKIX trust manager.
   *
   * @return An {@link SSLContext} with revocation checking enabled, or <code>null</code> if
   *         revocation checking is disabled or if creation fails.
   * @since 11.3.0
   */
  @Nullable
  protected SSLContext createRevocationSSLContext ()
  {
    final ERevocationCheckMode eMode = m_aSettings.getRevocationCheckMode ();
    ValueEnforcer.isFalse (eMode.isNone (), "RevocationCheckMode None is not acceptable here");

    try
    {
      // Load the default trust store (JRE cacerts or custom via system property) - cached in memory
      final KeyStore aDefaultTS = getSystemDefaultTrustStore ();
      if (aDefaultTS == null)
      {
        LOGGER.warn ("Cannot create revocation-enabled SSLContext because the default trust store could not be loaded");
        return null;
      }

      // Build a PKIXRevocationChecker with the desired options
      final CertPathBuilder aCPB = CertPathBuilder.getInstance ("PKIX");
      final PKIXRevocationChecker aRevChecker = (PKIXRevocationChecker) aCPB.getRevocationChecker ();

      final EnumSet <PKIXRevocationChecker.Option> aOptions = EnumSet.noneOf (PKIXRevocationChecker.Option.class);
      eMode.addAllOptionsTo (aOptions);
      if (m_aSettings.isRevocationCheckSoftFail ())
        aOptions.add (PKIXRevocationChecker.Option.SOFT_FAIL);
      aRevChecker.setOptions (aOptions);

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Creating revocation-enabled SSLContext with mode " + eMode + " and options " + aOptions);

      // Configure PKIX parameters with revocation enabled
      final PKIXBuilderParameters aPKIXParams = new PKIXBuilderParameters (aDefaultTS, new X509CertSelector ());
      aPKIXParams.setRevocationEnabled (true);
      aPKIXParams.addCertPathChecker (aRevChecker);

      // Initialize TrustManagerFactory with PKIX parameters
      final TrustManagerFactory aTMF = TrustManagerFactory.getInstance ("PKIX");
      aTMF.init (new CertPathTrustManagerParameters (aPKIXParams));

      final SSLContext aSSLContext = SSLContext.getInstance ("TLS");
      aSSLContext.init (null, aTMF.getTrustManagers (), null);
      return aSSLContext;
    }
    catch (final GeneralSecurityException ex)
    {
      LOGGER.error ("Failed to create SSLContext with revocation checking enabled", ex);
      return null;
    }
  }

  @Nullable
  protected DefaultClientTlsStrategy createCustomTlsSocketStrategy ()
  {
    try
    {
      ERevocationCheckMode eRevCheckMode = m_aSettings.getRevocationCheckMode ();

      // First try with a custom SSL context
      SSLContext aSSLContext = m_aSettings.getSSLContext ();
      if (aSSLContext != null)
      {
        // Custom SSLContext was provided by the user
        if (!eRevCheckMode.isNone ())
        {
          LOGGER.warn ("Revocation check mode '" +
                       eRevCheckMode +
                       "' is configured, but a custom SSLContext is also set. " +
                       "The custom SSLContext takes precedence; revocation checking is NOT applied.");
        }
      }
      else
      {
        // Create a new SSL Context
        if (!eRevCheckMode.isNone ())
        {
          // Create a new one with revocation check enabled - may fail with GeneralSecurityException
          aSSLContext = createRevocationSSLContext ();
          if (aSSLContext == null)
          {
            LOGGER.warn ("Revocation check mode '" +
                         eRevCheckMode +
                         "' was requested, but creating the revocation-enabled SSLContext failed. " +
                         "Falling back to the system default SSLContext - revocation checking is NOT applied.");

            // Just for logging
            eRevCheckMode = ERevocationCheckMode.NONE;
          }
        }

        if (aSSLContext == null)
        {
          // No custom SSLContext and no (successful) revocation context - use system default
          aSSLContext = SSLContexts.createDefault ();
        }
      }

      // Choose correct TLS configuration mode
      ITLSConfigurationMode aTLSConfigMode = m_aSettings.getTLSConfigurationMode ();
      if (aTLSConfigMode == null)
        aTLSConfigMode = HttpClientSettings.DEFAULT_TLS_CONFIG_MODE;

      // Custom hostname verifier preferred
      HostnameVerifier aHostnameVerifier = m_aSettings.getHostnameVerifier ();
      if (aHostnameVerifier == null)
        aHostnameVerifier = HttpsSupport.getDefaultHostnameVerifier ();

      if (LOGGER.isDebugEnabled ())
      {
        LOGGER.debug ("Using the following TLS versions: " + aTLSConfigMode.getAllTLSVersionIDs ());
        LOGGER.debug ("Using the following TLS cipher suites: " + aTLSConfigMode.getAllCipherSuites ());
        LOGGER.debug ("Using the following hostname verifier: " + aHostnameVerifier);
        LOGGER.debug ("Using the following revocation check mode: configured=" +
                      m_aSettings.getRevocationCheckMode () +
                      ", applied=" +
                      eRevCheckMode);
      }

      return new DefaultClientTlsStrategy (aSSLContext,
                                           aTLSConfigMode.getAllTLSVersionIDsAsArray (),
                                           aTLSConfigMode.getAllCipherSuitesAsArray (),
                                           SSLBufferMode.STATIC,
                                           aHostnameVerifier);
    }
    catch (final SSLInitializationException ex)
    {
      // Fall through
      LOGGER.warn ("Failed to init custom DefaultClientTlsStrategy - falling back to default TlsSocketStrategy", ex);
    }
    return null;
  }

  @Nullable
  public DefaultClientTlsStrategy createTlsSocketStrategy ()
  {
    DefaultClientTlsStrategy ret = createCustomTlsSocketStrategy ();
    if (ret != null)
      return ret;

    // We received a SSLInitializationException - use system defaults
    try
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Trying DefaultClientTlsStrategy.createSystemDefault ()");
      ret = DefaultClientTlsStrategy.createSystemDefault ();
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Using SSL socket factory with an SSL context based on system properties as described in JSSE Reference Guide.");
    }
    catch (final SSLInitializationException ex)
    {
      try
      {
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Trying DefaultClientTlsStrategy.createDefault ()");
        ret = DefaultClientTlsStrategy.createDefault ();
        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("Using SSL socket factory with an SSL context based on the standard JSSE trust material (cacerts file in the security properties directory). System properties are not taken into consideration.");
      }
      catch (final SSLInitializationException ex2)
      {
        // Fall through
      }
    }
    return ret;
  }

  /**
   * @return The socket configuration builder used by the {@link PoolingHttpClientConnectionManager}
   *         to create the default socket configuration.
   */
  public SocketConfig.@NonNull Builder createSocketConfigBuilder ()
  {
    return SocketConfig.custom ();
  }

  /**
   * @return The default connection configuration used by the
   *         {@link PoolingHttpClientConnectionManager}.
   */
  @NonNull
  public SocketConfig createSocketConfig ()
  {
    return createSocketConfigBuilder ().build ();
  }

  /**
   * @return The DNS resolver to be used for {@link PoolingHttpClientConnectionManager}. May be
   *         <code>null</code> to use the default.
   * @since 8.8.0
   */
  @Nullable
  public DnsResolver createDNSResolver ()
  {
    // If caching is active, use the default System resolver
    return m_aSettings.isUseDNSClientCache () ? SystemDefaultDnsResolver.INSTANCE : NonCachingDnsResolver.INSTANCE;
  }

  @NonNull
  public HttpClientConnectionManager createConnectionManager (@NonNull final TlsSocketStrategy aTlsSocketFactory)
  {
    final DnsResolver aDNSResolver = createDNSResolver ();
    final ConnectionConfig aConnectionConfig = createConnectionConfig ();
    final PoolingHttpClientConnectionManager aConnMgr = PoolingHttpClientConnectionManagerBuilder.create ()
                                                                                                 .setTlsSocketStrategy (aTlsSocketFactory)
                                                                                                 .setDnsResolver (aDNSResolver)
                                                                                                 .setDefaultConnectionConfig (aConnectionConfig)
                                                                                                 .build ();
    aConnMgr.setDefaultMaxPerRoute (100);
    aConnMgr.setMaxTotal (200);

    final SocketConfig aSocketConfig = createSocketConfig ();
    aConnMgr.setDefaultSocketConfig (aSocketConfig);

    final HttpClientConnectionManager ret;
    if (HttpDebugger.isEnabled ())
    {
      // Simply add a logging layer on top of aConnMgr
      final String sPrefix = "HttpClientConnectionManager[" + GlobalIDFactory.getNewIntID () + "].";
      ret = new MyDebugClientConnectionMgr (aConnMgr, sPrefix);
    }
    else
    {
      ret = aConnMgr;
    }

    return ret;
  }

  @NonNull
  public AsyncClientConnectionManager createAsyncConnectionManager (@NonNull final TlsStrategy aTlsStrategy)
  {
    final DnsResolver aDNSResolver = createDNSResolver ();
    final ConnectionConfig aConnectionConfig = createConnectionConfig ();
    final PoolingAsyncClientConnectionManager aConnMgr = PoolingAsyncClientConnectionManagerBuilder.create ()
                                                                                                   .setTlsStrategy (aTlsStrategy)
                                                                                                   .setDnsResolver (aDNSResolver)
                                                                                                   .setDefaultConnectionConfig (aConnectionConfig)
                                                                                                   .build ();
    aConnMgr.setDefaultMaxPerRoute (100);
    aConnMgr.setMaxTotal (200);

    final AsyncClientConnectionManager ret;
    if (HttpDebugger.isEnabled ())
    {
      // Simply add a logging layer on top of aConnMgr
      final String sPrefix = "AsyncClientConnectionManager[" + GlobalIDFactory.getNewIntID () + "].";
      ret = new MyDebugAsyncClientConnectionMgr (aConnMgr, sPrefix);
    }
    else
    {
      ret = aConnMgr;
    }

    return ret;
  }

  @Nullable
  public ConnectionReuseStrategy createConnectionReuseStrategy ()
  {
    if (m_aSettings.isUseKeepAlive ())
      return DefaultClientConnectionReuseStrategy.INSTANCE;

    // No connection reuse
    return (request, response, context) -> false;
  }

  public ConnectionConfig.@NonNull Builder createConnectionConfigBuilder ()
  {
    final ConnectionConfig.Builder ret = ConnectionConfig.custom ()
                                                         .setConnectTimeout (m_aSettings.getConnectTimeout ());
    // Only set if defined, to keep the Apache HttpClient default otherwise
    final TimeValue aValidateAfterInactivity = m_aSettings.getValidateAfterInactivityAsTimeValue ();
    if (aValidateAfterInactivity != null)
      ret.setValidateAfterInactivity (aValidateAfterInactivity);
    return ret;
  }

  @NonNull
  public ConnectionConfig createConnectionConfig ()
  {
    return createConnectionConfigBuilder ().build ();
  }

  public RequestConfig.@NonNull Builder createRequestConfigBuilder ()
  {
    return RequestConfig.custom ()
                        .setCookieSpec (StandardCookieSpec.STRICT)
                        .setConnectionRequestTimeout (m_aSettings.getConnectionRequestTimeout ())
                        .setResponseTimeout (m_aSettings.getResponseTimeout ())
                        .setCircularRedirectsAllowed (false)
                        .setRedirectsEnabled (m_aSettings.isFollowRedirects ())
                        .setProtocolUpgradeEnabled (m_aSettings.isProtocolUpgradeEnabled ());
  }

  @NonNull
  public RequestConfig createRequestConfig ()
  {
    return createRequestConfigBuilder ().build ();
  }

  @Nullable
  public CredentialsProvider createCredentialsProvider ()
  {
    final BasicCredentialsProvider aCredentialsProvider = new BasicCredentialsProvider ();
    final Function <IHttpProxySettings, EHandled> f = aHPS -> {
      if (aHPS.hasProxyHost () && aHPS.hasProxyCredentials ())
      {
        aCredentialsProvider.setCredentials (new AuthScope (aHPS.getProxyHost ()), aHPS.getProxyCredentials ());
        return EHandled.HANDLED;
      }
      return EHandled.UNHANDLED;
    };

    int nCount = 0;
    if (f.apply (m_aSettings.getGeneralProxy ()).isHandled ())
      nCount++;
    if (f.apply (m_aSettings.getHttpProxy ()).isHandled ())
      nCount++;
    if (f.apply (m_aSettings.getHttpsProxy ()).isHandled ())
      nCount++;

    // Only return it, if at least one setting is contained
    return nCount > 0 ? aCredentialsProvider : null;
  }

  @Nullable
  public HttpRequestRetryStrategy createRequestRetryStrategy (@Nonnegative final int nMaxRetries,
                                                              @NonNull final TimeValue aRetryInterval,
                                                              final boolean bRetryAlways)
  {
    return new HttpClientRetryStrategy (nMaxRetries, aRetryInterval, bRetryAlways);
  }

  @Nullable
  public HttpRoutePlanner createRoutePlanner (@NonNull final SchemePortResolver aSchemePortResolver)
  {
    final IHttpProxySettings aGeneralProxySettings = m_aSettings.getGeneralProxy ();
    final IHttpProxySettings aHttpProxySettings = m_aSettings.getHttpProxy ();
    final IHttpProxySettings aHttpsProxySettings = m_aSettings.getHttpsProxy ();

    final boolean bGeneralProxy = aGeneralProxySettings.hasProxyHost ();
    final boolean bHttpProxy = aHttpProxySettings.hasProxyHost ();
    final boolean bHttpsProxy = aHttpsProxySettings.hasProxyHost ();
    if (!bGeneralProxy && !bHttpProxy && !bHttpsProxy)
      return null;

    // If a route planner is used, the HttpClientBuilder MUST NOT use the
    // proxy, because this would have precedence

    if (bGeneralProxy && !bHttpProxy && !bHttpsProxy && aGeneralProxySettings.nonProxyHosts ().isEmpty ())
    {
      // Simplest version - proxy for all hosts
      return new DefaultProxyRoutePlanner (aGeneralProxySettings.getProxyHost (), aSchemePortResolver);
    }

    // Some custom configuration is needed

    // Determine the proxy settings per protocol
    final IHttpProxySettings aEffectiveHttpProxySettings = bHttpProxy ? aHttpProxySettings : aGeneralProxySettings;
    final IHttpProxySettings aEffectiveHttpsProxySettings = bHttpsProxy ? aHttpsProxySettings : aGeneralProxySettings;

    // Clone set here to avoid concurrent modification
    final ICommonsSet <String> aGeneralNonProxyHosts = aGeneralProxySettings.getAllNonProxyHosts ();
    final ICommonsSet <String> aEffectiveHttpNonProxyHosts = aEffectiveHttpProxySettings.getAllNonProxyHosts ();
    final ICommonsSet <String> aEffectiveHttpsNonProxyHosts = aEffectiveHttpsProxySettings.getAllNonProxyHosts ();

    return new DefaultRoutePlanner (aSchemePortResolver)
    {
      @Override
      protected HttpHost determineProxy (@NonNull final HttpHost aTarget,
                                         @NonNull final HttpContext aContext) throws HttpException
      {
        final String sSchemeName = aTarget.getSchemeName ();
        final String sHostName = aTarget.getHostName ();

        final IHttpProxySettings aEffectiveProxySettings;
        final ICommonsSet <String> aEffectiveNonProxyHosts;

        if (sSchemeName.equals (URIScheme.HTTP.getId ()))
        {
          // Use settings specifically for the "http" protocol
          if (LOGGER.isDebugEnabled ())
            LOGGER.debug ("Choosing " + (bHttpProxy ? "specific" : "general") + " http proxy settings");

          aEffectiveProxySettings = aEffectiveHttpProxySettings;
          aEffectiveNonProxyHosts = aEffectiveHttpNonProxyHosts;
        }
        else
          if (sSchemeName.equals (URIScheme.HTTPS.getId ()))
          {
            // Use settings specifically for the "https" protocol
            if (LOGGER.isDebugEnabled ())
              LOGGER.debug ("Choosing " + (bHttpsProxy ? "specific" : "general") + " https proxy settings");

            aEffectiveProxySettings = aEffectiveHttpsProxySettings;
            aEffectiveNonProxyHosts = aEffectiveHttpsNonProxyHosts;
          }
          else
          {
            // Use the general settings for any other protocol
            if (LOGGER.isDebugEnabled ())
              LOGGER.debug ("Choosing general proxy settings");

            aEffectiveProxySettings = aGeneralProxySettings;
            aEffectiveNonProxyHosts = aGeneralNonProxyHosts;
          }

        if (aEffectiveProxySettings.hasProxyHost ())
        {
          if (aEffectiveNonProxyHosts.contains (sHostName))
          {
            // Return direct route
            LOGGER.info ("Not using proxy host for route to '" +
                         sHostName +
                         "' because it is in the non-proxy host list");
            return null;
          }

          if (LOGGER.isDebugEnabled ())
            LOGGER.debug ("Using proxy host " +
                          aEffectiveProxySettings.getProxyHost () +
                          " for route to '" +
                          sHostName +
                          "'");
          return aEffectiveProxySettings.getProxyHost ();
        }

        // Proxy settings did not define a proxy host
        return null;
      }
    };
  }

  @NonNull
  public HttpClientBuilder createHttpClientBuilder ()
  {
    final TlsSocketStrategy aTlsSocketStrategy = createTlsSocketStrategy ();
    if (aTlsSocketStrategy == null)
      throw new IllegalStateException ("Failed to create TlsSocketStrategy");

    final SchemePortResolver aSchemePortResolver = createSchemePortResolver ();
    final HttpClientConnectionManager aConnMgr = createConnectionManager (new CapturingTlsSocketStrategy (aTlsSocketStrategy));
    final ConnectionReuseStrategy aConnectionReuseStrategy = createConnectionReuseStrategy ();
    final RequestConfig aRequestConfig = createRequestConfig ();

    // The credentials provider contains the proxy credentials
    final CredentialsProvider aCredentialsProvider = createCredentialsProvider ();

    // The route planner considers the proxy host
    final HttpRoutePlanner aRoutePlanner = createRoutePlanner (aSchemePortResolver);

    final HttpClientBuilder ret = HttpClients.custom ()
                                             .setSchemePortResolver (aSchemePortResolver)
                                             .setConnectionManager (aConnMgr)
                                             .setDefaultRequestConfig (aRequestConfig)
                                             .setDefaultCredentialsProvider (aCredentialsProvider)
                                             .setRoutePlanner (aRoutePlanner)
                                             .setConnectionReuseStrategy (aConnectionReuseStrategy);

    if (m_aSettings.isCookieManagementEnabled ())
    {
      // Add cookies
      ret.addRequestInterceptorLast (new RequestAddCookies ());
    }
    else
    {
      // Neither store received cookies nor send any
      ret.disableCookieManagement ();
    }

    // Set retry handler (if needed)
    if (m_aSettings.isDisableAutomaticRetries ())
      ret.disableAutomaticRetries ();
    else
      if (m_aSettings.hasRetries ())
        ret.setRetryStrategy (createRequestRetryStrategy (m_aSettings.getRetryCount (),
                                                          m_aSettings.getRetryIntervalAsTimeValue (),
                                                          m_aSettings.isRetryAlways ()));

    // Evict stale connections in the background (if needed)
    if (m_aSettings.isEvictExpiredConnections ())
      ret.evictExpiredConnections ();
    final TimeValue aEvictIdleConnectionsAfter = m_aSettings.getEvictIdleConnectionsAfterAsTimeValue ();
    if (aEvictIdleConnectionsAfter != null)
      ret.evictIdleConnections (aEvictIdleConnectionsAfter);

    // Set user agent (if any)
    if (m_aSettings.hasUserAgent ())
      ret.setUserAgent (m_aSettings.getUserAgent ());

    return ret;
  }

  @NonNull
  public CloseableHttpClient createHttpClient ()
  {
    final HttpClientBuilder aBuilder = createHttpClientBuilder ();
    return aBuilder.build ();
  }

  public void applyTo (@NonNull final HttpAsyncClientBuilder aBuilder)
  {
    final DefaultClientTlsStrategy aTlsStrategy = createTlsSocketStrategy ();
    if (aTlsStrategy == null)
      throw new IllegalStateException ("Failed to create TlsStrategy");

    final SchemePortResolver aSchemePortResolver = createSchemePortResolver ();
    final AsyncClientConnectionManager aConnMgr = createAsyncConnectionManager (aTlsStrategy);
    final ConnectionReuseStrategy aConnectionReuseStrategy = createConnectionReuseStrategy ();
    final RequestConfig aRequestConfig = createRequestConfig ();

    // The credentials provider contains the proxy credentials
    final CredentialsProvider aCredentialsProvider = createCredentialsProvider ();

    // The route planner considers the proxy host
    final HttpRoutePlanner aRoutePlanner = createRoutePlanner (aSchemePortResolver);

    aBuilder.setSchemePortResolver (aSchemePortResolver)
            .setConnectionManager (aConnMgr)
            .setDefaultRequestConfig (aRequestConfig)
            .setDefaultCredentialsProvider (aCredentialsProvider)
            .setRoutePlanner (aRoutePlanner)
            .setConnectionReuseStrategy (aConnectionReuseStrategy);

    if (m_aSettings.isCookieManagementEnabled ())
    {
      // Add cookies
      aBuilder.addRequestInterceptorLast (new RequestAddCookies ());
    }
    else
    {
      // Neither store received cookies nor send any
      aBuilder.disableCookieManagement ();
    }

    // Set retry handler (if needed)
    if (m_aSettings.isDisableAutomaticRetries ())
      aBuilder.disableAutomaticRetries ();
    else
      if (m_aSettings.hasRetries ())
        aBuilder.setRetryStrategy (createRequestRetryStrategy (m_aSettings.getRetryCount (),
                                                               m_aSettings.getRetryIntervalAsTimeValue (),
                                                               m_aSettings.isRetryAlways ()));

    // Evict stale connections in the background (if needed)
    if (m_aSettings.isEvictExpiredConnections ())
      aBuilder.evictExpiredConnections ();
    final TimeValue aEvictIdleConnectionsAfter = m_aSettings.getEvictIdleConnectionsAfterAsTimeValue ();
    if (aEvictIdleConnectionsAfter != null)
      aBuilder.evictIdleConnections (aEvictIdleConnectionsAfter);

    // Set user agent (if any)
    if (m_aSettings.hasUserAgent ())
      aBuilder.setUserAgent (m_aSettings.getUserAgent ());
  }
}
