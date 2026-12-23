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
package com.helger.jsch.tunnel;

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Pattern;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.io.nonblocking.NonBlockingBufferedReader;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.io.file.FileHelper;
import com.helger.jsch.proxy.SshProxy;
import com.helger.jsch.session.AbstractSessionFactoryBuilder;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;

/**
 * Manages a collection of tunnels. This implementation will:
 * <ul>
 * <li>Ensure a minimum number of ssh connections are made</li>
 * <li>Ensure all connections are open/closed at the same time</li>
 * <li>Provide a convenient syntax for defining tunnels</li>
 * </ul>
 */
@NotThreadSafe
public class TunnelConnectionManager implements Closeable
{
  private static final Pattern PATTERN_TUNNELS_CFG_COMMENT_LINE = Pattern.compile ("^\\s*(?:#.*)?$");
  private static final Logger LOGGER = LoggerFactory.getLogger (TunnelConnectionManager.class);

  private final ISessionFactory m_aBaseSessionFactory;
  private ICommonsList <TunnelConnection> m_aTunnelConnections;

  /**
   * Creates a TunnelConnectionManager that will use the <code>baseSessionFactory</code> to obtain
   * its session connections. Because this constructor does not set the tunnel connections for you,
   * you will need to call {@link #setTunnelConnections(Iterable)}.
   *
   * @param aBaseSessionFactory
   *        The session factory
   * @throws JSchException
   *         For connection failures
   * @see #setTunnelConnections(Iterable)
   */
  public TunnelConnectionManager (final ISessionFactory aBaseSessionFactory) throws JSchException
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Creating TunnelConnectionManager");
    m_aBaseSessionFactory = aBaseSessionFactory;
  }

  /**
   * Creates a TunnelConnectionManager that will use the <code>baseSessionFactory</code> to obtain
   * its session connections and provide the tunnels specified.
   *
   * @param aBaseSessionFactory
   *        The session factory
   * @param aPathAndSpecList
   *        A list of {@link #setTunnelConnections(Iterable) path and spec} strings
   * @throws JSchException
   *         For connection failures
   * @see #setTunnelConnections(Iterable)
   */
  public TunnelConnectionManager (final ISessionFactory aBaseSessionFactory,
                                  final String... aPathAndSpecList) throws JSchException
  {
    this (aBaseSessionFactory, Arrays.asList (aPathAndSpecList));
  }

  /**
   * Creates a TunnelConnectionManager that will use the <code>baseSessionFactory</code> to obtain
   * its session connections and provide the tunnels specified.
   *
   * @param aBaseSessionFactory
   *        The session factory
   * @param aPathAndSpecList
   *        A list of {@link #setTunnelConnections(Iterable) path and spec} strings
   * @throws JSchException
   *         For connection failures
   * @see #setTunnelConnections(Iterable)
   */
  public TunnelConnectionManager (final ISessionFactory aBaseSessionFactory,
                                  final Iterable <String> aPathAndSpecList) throws JSchException
  {
    this (aBaseSessionFactory);
    setTunnelConnections (aPathAndSpecList);
  }

  /**
   * Closes all sessions and their associated tunnels.
   *
   * @see com.helger.jsch.tunnel.TunnelConnection#close()
   */
  @Override
  public void close ()
  {
    if (m_aTunnelConnections != null)
      for (final TunnelConnection aTunnelConnection : m_aTunnelConnections)
        StreamHelper.close (aTunnelConnection);
  }

  /**
   * Will re-open any connections that are not still open.
   *
   * @throws JSchException
   *         For connection failures
   */
  public void ensureOpen () throws JSchException
  {
    for (final TunnelConnection aTunnelConnection : m_aTunnelConnections)
      if (!aTunnelConnection.isOpen ())
        aTunnelConnection.reopen ();
  }

  /**
   * Returns the tunnel matching the supplied values, or <code>null</code> if there isn't one that
   * matches.
   *
   * @param sDestinationHostname
   *        The tunnels destination hostname
   * @param nDestinationPort
   *        The tunnels destination port
   * @return The tunnel matching the supplied values
   * @see com.helger.jsch.tunnel.TunnelConnection#getTunnel(String, int)
   */
  @Nullable
  public Tunnel getTunnel (final String sDestinationHostname, final int nDestinationPort)
  {
    // might be better to cache, but dont anticipate massive numbers
    // of tunnel connections...
    for (final TunnelConnection aTunnelConnection : m_aTunnelConnections)
    {
      final Tunnel aTunnel = aTunnelConnection.getTunnel (sDestinationHostname, nDestinationPort);
      if (aTunnel != null)
        return aTunnel;
    }
    return null;
  }

  /**
   * Opens all the necessary sessions and connects all of the tunnels.
   *
   * @throws JSchException
   *         For connection failures
   * @see com.helger.jsch.tunnel.TunnelConnection#open()
   */
  public void open () throws JSchException
  {
    for (final TunnelConnection aTunnelConnection : m_aTunnelConnections)
      aTunnelConnection.open ();
  }

  /**
   * Creates a set of tunnel connections based upon the contents of <code>tunnelsConfig</code>. The
   * format of this file is one path and tunnel per line. Comments and empty lines are allowed and
   * are excluded using the pattern <code>^\s*(?:#.*)?$</code>.
   *
   * @param aTunnelsConfig
   *        A file containing tunnel configuration
   * @param aCharset
   *        Charset to use. May not be <code>null</code>.
   * @throws IOException
   *         If unable to read from <code>tunnelsConfig</code>
   * @throws JSchException
   *         For connection failures
   */
  public void setTunnelConnectionsFromFile (final File aTunnelsConfig,
                                            @NonNull final Charset aCharset) throws IOException, JSchException
  {
    final ICommonsList <String> aLines = new CommonsArrayList <> ();
    try (final NonBlockingBufferedReader aReader = new NonBlockingBufferedReader (FileHelper.getReader (aTunnelsConfig,
                                                                                                        aCharset)))
    {
      String sLine;
      while ((sLine = aReader.readLine ()) != null)
      {
        if (PATTERN_TUNNELS_CFG_COMMENT_LINE.matcher (sLine).matches ())
          continue;
        aLines.add (sLine);
      }
    }
    setTunnelConnections (aLines);
  }

  /**
   * Creates a set of tunnel connections based upon the pathAndTunnels. Each entry of pathAndTunnels
   * must be of the form (in
   * <a href="https://en.wikipedia.org/wiki/Extended_Backus%E2%80%93Naur_Form" >EBNF</a>):
   *
   * <pre>
   * path and tunnels = path and tunnel, {new line, path and tunnel}
   * path and tunnel = path, "|", tunnel
   * new line = "\n"
   * path = path part, {"-&gt;", path part}
   * path part = {user, "@"}, hostname
   * tunnel = {local part}, ":", destination hostname, ":", destination port
   * local part = {local alias, ":"}, local port
   * local alias = hostname
   * local port = port
   * destination hostname = hostname
   * destination port = port
   * user = ? user name ?
   * hostname = ? hostname ?
   * port = ? port ?
   * </pre>
   * <p>
   * For example:
   * </p>
   * <p>
   * <code>
   * jimhenson@admin.muppets.com-&gt;animal@drteethandtheelectricmahem.muppets.com|drteeth:8080:drteeth.muppets.com:80
   * </code>
   * </p>
   * <p>
   * Says open an ssh connection as user <code>jimhenson</code> to host
   * <code>admin.muppets.com</code>. Then, through that connection, open a connection as user
   * <code>animal</code> to host <code>drteethandtheelectricmahem.muppets.com</code>. Then map local
   * port <code>8080</code> on the interface with alias <code>drteeth</code> through the two-hop
   * tunnel to port <code>80</code> on <code>drteeth.muppets.com</code>.
   * </p>
   *
   * @param aPathAndSpecList
   *        A list of path and spec entries
   * @throws JSchException
   *         For connection failures
   */
  public void setTunnelConnections (@NonNull final Iterable <String> aPathAndSpecList) throws JSchException
  {
    final ICommonsMap <String, ICommonsSet <Tunnel>> aMap = new CommonsHashMap <> ();
    for (final String sItem : aPathAndSpecList)
    {
      final String [] aPathAndSpec = StringHelper.getExplodedArray ('|', sItem.trim (), 2);
      aMap.computeIfAbsent (aPathAndSpec[0], k -> new CommonsHashSet <> ()).add (new Tunnel (aPathAndSpec[1]));
    }

    m_aTunnelConnections = new CommonsArrayList <> ();
    final SessionFactoryCache aSessionFactoryCache = new SessionFactoryCache (m_aBaseSessionFactory);
    for (final Map.Entry <String, ICommonsSet <Tunnel>> aEntry : aMap.entrySet ())
    {
      final String sPath = aEntry.getKey ();
      m_aTunnelConnections.add (new TunnelConnection (aSessionFactoryCache.getSessionFactory (sPath),
                                                      aEntry.getValue ().getCopyAsList ()));
    }
  }

  /*
   * Used to ensure duplicate paths are not created which will minimize the number of connections
   * needed.
   */
  static class SessionFactoryCache
  {
    private final ICommonsMap <String, ISessionFactory> m_aSessionFactoryByPath;
    private final ISessionFactory m_aDefaultSessionFactory;

    SessionFactoryCache (final ISessionFactory aBaseSessionFactory)
    {
      m_aDefaultSessionFactory = aBaseSessionFactory;
      m_aSessionFactoryByPath = new CommonsHashMap <> ();
    }

    public ISessionFactory getSessionFactory (final String sPath) throws JSchException
    {
      ISessionFactory aSessionFactory = null;
      final StringBuilder aKey = new StringBuilder ();
      for (final String sPart : StringHelper.getExploded ("->", sPath))
      {
        if (aKey.length () > 0)
          aKey.append ("->");
        aKey.append (sPart);

        final String sKey = aKey.toString ();
        final ISessionFactory aCachedSessionFactory = m_aSessionFactoryByPath.get (sKey);
        if (aCachedSessionFactory != null)
        {
          // Continue with the next hop based on the cached factory
          aSessionFactory = aCachedSessionFactory;
          continue;
        }

        final AbstractSessionFactoryBuilder aBuilder;
        if (aSessionFactory == null)
          aBuilder = m_aDefaultSessionFactory.newSessionFactoryBuilder ();
        else
          aBuilder = aSessionFactory.newSessionFactoryBuilder ().setProxy (new SshProxy (aSessionFactory));

        // start with [username@]hostname[:port]
        final String [] aUserAtHost = StringHelper.getExplodedArray ('@', sPart, 2);
        final String sHostname;
        if (aUserAtHost.length == 2)
        {
          aBuilder.setUsername (aUserAtHost[0]);
          sHostname = aUserAtHost[1];
        }
        else
        {
          sHostname = aUserAtHost[0];
        }

        // left with hostname[:port]
        final String [] aHostColonPort = StringHelper.getExplodedArray (':', sHostname, 2);
        aBuilder.setHostname (aHostColonPort[0]);
        if (aHostColonPort.length == 2)
        {
          aBuilder.setPort (Integer.parseInt (aHostColonPort[1]));
        }

        aSessionFactory = aBuilder.build ();
        m_aSessionFactoryByPath.put (sKey, aSessionFactory);
      }
      return aSessionFactory;
    }
  }
}
