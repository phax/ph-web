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
package com.helger.jsch.session;

import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.CheckForSigned;
import com.helger.annotation.WillClose;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.jsch.JSchInit;
import com.jcraft.jsch.Identity;
import com.jcraft.jsch.IdentityRepository;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Proxy;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.UserInfo;

/**
 * The default implementation of {@link com.helger.jsch.session.ISessionFactory SessionFactory}.
 * This class provides sane defaults for all <i>conventional</i> configuration including
 * <ul>
 * <li><b>username</b>: System property <code>user.name</code></li>
 * <li><b>hostname</b>: localhost</li>
 * <li><b>port</b>: 22</li>
 * <li><b>.ssh directory:</b> System property <code>jsch.dotSsh</code>, or system property
 * <code>user.home</code> concatenated with <code>"/.ssh"</code></li>
 * <li><b>known hosts:</b> System property <code>jsch.knownHosts.file</code> or, .ssh directory
 * concatenated with <code>"/known_hosts"</code>.</li>
 * <li><b>private keys:</b> First checks system property <code>jsch.privateKey.files</code> split on
 * <code>","</code>, otherwise, .ssh directory concatenated with all 3 of <code>"/id_rsa"</code>,
 * <code>"/id_dsa"</code>, and <code>"/id_ecdsa"</code> if they exist.</li>
 * </ul>
 */
@NotThreadSafe
public class DefaultSessionFactory implements ISessionFactory
{
  public static final String PROPERTY_JSCH_DOT_SSH = "jsch.dotSsh";
  public static final String PROPERTY_JSCH_KNOWN_HOSTS_FILE = "jsch.knownHosts.file";
  public static final String PROPERTY_JSCH_PRIVATE_KEY_FILES = "jsch.privateKey.files";

  private static final Logger LOGGER = LoggerFactory.getLogger (DefaultSessionFactory.class);

  private final JSch m_aJSch;
  private ICommonsMap <String, String> m_aConfig;
  private String m_sHostname;
  private String m_sPassword;
  private int m_nPort = SSH_PORT;
  private Proxy m_aProxy;
  private UserInfo m_aUserInfo;
  private String m_sUsername;

  // Status vars
  private File m_aDotSshDir;

  /**
   * Creates a default DefaultSessionFactory.
   */
  public DefaultSessionFactory ()
  {
    this (null, null, -1);
  }

  /**
   * Constructs a DefaultSessionFactory with the supplied properties.
   *
   * @param sUsername
   *        The username
   * @param sHostname
   *        The hostname
   * @param nPort
   *        The port
   */
  public DefaultSessionFactory (@Nullable final String sUsername,
                                @Nullable final String sHostname,
                                @CheckForSigned final int nPort)
  {
    JSchInit.init ();
    m_aJSch = new JSch ();

    try
    {
      _setDefaultIdentities ();
    }
    catch (final JSchException ex)
    {
      LOGGER.warn ("Unable to set default identities: ", ex);
    }

    try
    {
      _setDefaultKnownHosts ();
    }
    catch (final JSchException ex)
    {
      LOGGER.warn ("Unable to set default known_hosts: ", ex);
    }

    if (sUsername == null)
      m_sUsername = System.getProperty ("user.name").toLowerCase (Locale.US);
    else
      m_sUsername = sUsername;

    if (sHostname == null)
      m_sHostname = "localhost";
    else
      m_sHostname = sHostname;

    if (nPort < 0)
      m_nPort = SSH_PORT;
    else
      m_nPort = nPort;
  }

  private DefaultSessionFactory (final JSch aJSch,
                                 final String sUsername,
                                 final String sHostname,
                                 final int nPort,
                                 final Proxy aProxy)
  {
    m_aJSch = aJSch;
    m_sUsername = sUsername;
    m_sHostname = sHostname;
    m_nPort = nPort;
    m_aProxy = aProxy;
  }

  private void _clearIdentityRepository () throws JSchException
  {
    // revert to default identity repo
    m_aJSch.setIdentityRepository (null);
    m_aJSch.removeAllIdentity ();
  }

  @NonNull
  private File _dotSshDir ()
  {
    if (m_aDotSshDir == null)
    {
      final String sDotSsh = System.getProperty (PROPERTY_JSCH_DOT_SSH);
      if (sDotSsh != null)
        m_aDotSshDir = new File (sDotSsh);
      else
        m_aDotSshDir = new File (new File (System.getProperty ("user.home")), ".ssh");
    }
    return m_aDotSshDir;
  }

  /**
   * Sets the configuration options for the sessions created by this factory. This method will
   * replace the current SessionFactory <code>config</code> map. If you want to add, rather than
   * replace, see {@link #setConfig(String, String)}. All of these options will be added one at a
   * time using {@link com.jcraft.jsch.Session#setConfig(String, String) Session.setConfig(String,
   * String)}. Details on the supported options can be found in the source for
   * <code>com.jcraft.jsch.Session#applyConfig()</code>
   *
   * @param aConfig
   *        The configuration options
   * @see com.jcraft.jsch.Session#setConfig(java.util.Hashtable)
   */
  public void setConfig (final ICommonsMap <String, String> aConfig)
  {
    m_aConfig = aConfig;
  }

  /**
   * Adds a single configuration options for the sessions created by this factory. Details on the
   * supported options can be found in the source for
   * <code>com.jcraft.jsch.Session#applyConfig()</code>
   *
   * @param sKey
   *        The name of the option
   * @param sValue
   *        The value of the option
   * @see #setConfig(ICommonsMap)
   * @see com.jcraft.jsch.Session#setConfig(java.util.Hashtable)
   */
  public void setConfig (@NonNull final String sKey, @NonNull final String sValue)
  {
    if (m_aConfig == null)
      m_aConfig = new CommonsHashMap <> ();
    m_aConfig.put (sKey, sValue);
  }

  @Nullable
  public String getHostname ()
  {
    return m_sHostname;
  }

  /**
   * Sets the hostname.
   *
   * @param sHostname
   *        The hostname.
   */
  public void setHostname (final String sHostname)
  {
    m_sHostname = sHostname;
  }

  /**
   * Sets the {@code password} used to authenticate {@code username}. This mode of authentication is
   * not recommended as it would keep the password in memory and if the application dies and writes
   * a heap dump, it would be available. Using {@link Identity} would be better, or even using ssh
   * agent support.
   *
   * @param sPassword
   *        the password for {@code username}
   */
  public void setPassword (final String sPassword)
  {
    m_sPassword = sPassword;
  }

  public int getPort ()
  {
    return m_nPort;
  }

  /**
   * Sets the port.
   *
   * @param nPort
   *        The port
   */
  public void setPort (final int nPort)
  {
    m_nPort = nPort;
  }

  @Nullable
  public Proxy getProxy ()
  {
    return m_aProxy;
  }

  /**
   * Sets the proxy through which all connections will be piped.
   *
   * @param aProxy
   *        The proxy
   */
  public void setProxy (@Nullable final Proxy aProxy)
  {
    m_aProxy = aProxy;
  }

  public @Nullable String getUsername ()
  {
    return m_sUsername;
  }

  /**
   * Sets the username.
   *
   * @param sUsername
   *        The username
   */
  public void setUsername (final @Nullable String sUsername)
  {
    m_sUsername = sUsername;
  }

  public @Nullable UserInfo getUserInfo ()
  {
    return m_aUserInfo;
  }

  /**
   * Sets the {@code UserInfo} for use with {@code keyboard-interactive} authentication. This may be
   * useful, however, setting the password with {@link #setPassword(String)} is likely sufficient.
   *
   * @param aUserInfo
   *        User info
   * @see <a href= "http://www.jcraft.com/jsch/examples/UserAuthKI.java.html">Keyboard Interactive
   *      Authentication Example</a>
   */
  public void setUserInfo (@Nullable final UserInfo aUserInfo)
  {
    m_aUserInfo = aUserInfo;
  }

  private void _setDefaultKnownHosts () throws JSchException
  {
    final String sKnownHosts = System.getProperty (PROPERTY_JSCH_KNOWN_HOSTS_FILE);
    if (StringHelper.isNotEmpty (sKnownHosts))
    {
      setKnownHosts (sKnownHosts);
    }
    else
    {
      final File aKnownHostsFile = new File (_dotSshDir (), "known_hosts");
      if (aKnownHostsFile.exists ())
        setKnownHosts (aKnownHostsFile.getAbsolutePath ());
    }
  }

  private void _setDefaultIdentities () throws JSchException
  {
    boolean bIdentitiesSet = false;
    if (!bIdentitiesSet)
    {
      final String sPrivateKeyFilesString = System.getProperty (PROPERTY_JSCH_PRIVATE_KEY_FILES);
      if (StringHelper.isNotEmpty (sPrivateKeyFilesString))
      {
        LOGGER.info ("Using local identities from " + PROPERTY_JSCH_PRIVATE_KEY_FILES + ": " + sPrivateKeyFilesString);
        setIdentitiesFromPrivateKeys (StringHelper.getExploded (',', sPrivateKeyFilesString));
        bIdentitiesSet = true;
      }
    }
    if (!bIdentitiesSet)
    {
      final ICommonsList <String> aPrivateKeyFiles = new CommonsArrayList <> ();
      for (final File aFile : new File [] { new File (_dotSshDir (), "id_rsa"),
                                            new File (_dotSshDir (), "id_dsa"),
                                            new File (_dotSshDir (), "id_ecdsa") })
        if (aFile.exists ())
          aPrivateKeyFiles.add (aFile.getAbsolutePath ());
      LOGGER.info ("Using local identities: " + aPrivateKeyFiles);
      setIdentitiesFromPrivateKeys (aPrivateKeyFiles);
    }
  }

  /**
   * Configures this factory to use a single identity authenticated by the supplied private key. The
   * private key should be the path to a private key file in OpenSSH format. Clears out the current
   * {@link IdentityRepository} before adding this key.
   *
   * @param sPrivateKey
   *        Path to a private key file
   * @throws JSchException
   *         If the key is invalid
   */
  public void setIdentityFromPrivateKey (@Nullable final String sPrivateKey) throws JSchException
  {
    if (sPrivateKey != null)
    {
      _clearIdentityRepository ();
      m_aJSch.addIdentity (sPrivateKey);
    }
  }

  /**
   * Configures this factory to use a single identity authenticated by the supplied private key and
   * pass phrase. The private key should be the path to a private key file in OpenSSH format. Clears
   * out the current {@link IdentityRepository} before adding this key.
   *
   * @param sPrivateKey
   *        Path to a private key file
   * @param sPassPhrase
   *        Pass phrase for private key
   * @throws JSchException
   *         If the key is invalid
   */
  public void setIdentityFromPrivateKey (@Nullable final String sPrivateKey,
                                         @Nullable final String sPassPhrase) throws JSchException
  {
    if (sPrivateKey != null)
    {
      _clearIdentityRepository ();
      m_aJSch.addIdentity (sPrivateKey, sPassPhrase == null ? null : sPassPhrase.getBytes (StandardCharsets.UTF_8));
    }
  }

  /**
   * Configures this factory to use a list of identities authenticated by the supplied private keys.
   * The private keys should be the paths to a private key files in OpenSSH format. Clears out the
   * current {@link IdentityRepository} before adding these keys.
   *
   * @param aPrivateKeys
   *        A list of paths to private key files
   * @throws JSchException
   *         If one (or more) of the keys are invalid
   */
  public void setIdentitiesFromPrivateKeys (@NonNull final List <String> aPrivateKeys) throws JSchException
  {
    _clearIdentityRepository ();
    for (final String sPrivateKey : aPrivateKeys)
    {
      m_aJSch.addIdentity (sPrivateKey);
    }
  }

  /**
   * Sets the {@link IdentityRepository} for this factory. This will replace any current
   * IdentityRepository, so you should be sure to call this before any of the
   * <code>setIdentit(y|ies)Xxx</code> if you plan on using both.
   *
   * @param aIdentityRepository
   *        The identity repository
   * @see JSch#setIdentityRepository(IdentityRepository)
   */
  public void setIdentityRepository (final IdentityRepository aIdentityRepository)
  {
    m_aJSch.setIdentityRepository (aIdentityRepository);
  }

  /**
   * Sets the known hosts from the stream. Mostly useful if you distribute your known_hosts in the
   * jar for your application rather than allowing users to manage their own known hosts.
   *
   * @param aKnownHosts
   *        A stream of known hosts
   * @throws JSchException
   *         If an I/O error occurs
   * @see JSch#setKnownHosts(InputStream)
   */
  public void setKnownHosts (@NonNull @WillClose final InputStream aKnownHosts) throws JSchException
  {
    m_aJSch.setKnownHosts (aKnownHosts);
  }

  /**
   * Sets the known hosts from a file at path <code>knownHosts</code>.
   *
   * @param sKnownHosts
   *        The path to a known hosts file
   * @throws JSchException
   *         If an I/O error occurs
   * @see JSch#setKnownHosts(String)
   */
  public void setKnownHosts (@Nullable final String sKnownHosts) throws JSchException
  {
    if (sKnownHosts != null)
      m_aJSch.setKnownHosts (sKnownHosts);
  }

  @NonNull
  public Session createSession () throws JSchException
  {
    final Session ret = m_aJSch.getSession (m_sUsername, m_sHostname, m_nPort);
    if (m_aConfig != null)
      for (final Map.Entry <String, String> aEntry : m_aConfig.entrySet ())
        ret.setConfig (aEntry.getKey (), aEntry.getValue ());

    if (m_aProxy != null)
      ret.setProxy (m_aProxy);

    if (m_sPassword != null)
      ret.setPassword (m_sPassword.getBytes (StandardCharsets.UTF_8));

    if (m_aUserInfo != null)
      ret.setUserInfo (m_aUserInfo);

    return ret;
  }

  @NonNull
  public AbstractSessionFactoryBuilder newSessionFactoryBuilder ()
  {
    return new AbstractSessionFactoryBuilder (m_aJSch,
                                              m_sUsername,
                                              m_sHostname,
                                              m_nPort,
                                              m_aProxy,
                                              m_aConfig,
                                              m_aUserInfo)
    {
      @Override
      @NonNull
      public ISessionFactory build ()
      {
        final DefaultSessionFactory ret = new DefaultSessionFactory (m_aJsch,
                                                                     m_sUsername,
                                                                     m_sHostname,
                                                                     m_nPort,
                                                                     m_aProxy);
        ret.m_aConfig = m_aConfig;
        ret.m_sPassword = m_sPassword;
        ret.m_aUserInfo = m_aUserInfo;
        return ret;
      }
    };
  }
}
