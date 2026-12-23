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
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.io.stream.StreamHelper;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;

/**
 * A TunnelConnection represents an ssh connection that opens one or more
 * {@link com.helger.jsch.tunnel.Tunnel Tunnel's}.
 */
@NotThreadSafe
public class TunnelConnection implements Closeable
{
  private static final Logger LOGGER = LoggerFactory.getLogger (TunnelConnection.class);

  private final ICommonsMap <String, Tunnel> m_aTunnelsByDestination;
  private final ISessionFactory m_aSessionFactory;
  private final Iterable <Tunnel> m_aTunnels;
  private Session m_aSession;

  @NonNull
  @Nonempty
  private static String _hostnamePortKey (final String sHostname, final int nPort)
  {
    return sHostname + ":" + nPort;
  }

  @NonNull
  @Nonempty
  private static String _hostnamePortKey (@NonNull final Tunnel aTunnel)
  {
    return _hostnamePortKey (aTunnel.getDestinationHostname (), aTunnel.getDestinationPort ());
  }

  /**
   * Creates a TunnelConnection using the the <code>sessionFactory</code> to obtain its ssh
   * connection with a single tunnel defined by
   * {@link com.helger.jsch.tunnel.Tunnel#Tunnel(int, String, int) Tunnel(localPort,
   * destinationHostname, destinationPort)}.
   *
   * @param aSessionFactory
   *        The sessionFactory
   * @param nLocalPort
   *        The local port to bind to
   * @param sDestinationHostname
   *        The destination hostname to tunnel to
   * @param nDestinationPort
   *        The destination port to tunnel to
   */
  public TunnelConnection (final ISessionFactory aSessionFactory,
                           final int nLocalPort,
                           final String sDestinationHostname,
                           final int nDestinationPort)
  {
    this (aSessionFactory, new Tunnel (nLocalPort, sDestinationHostname, nDestinationPort));
  }

  /**
   * Creates a TunnelConnection using the the <code>sessionFactory</code> to obtain its ssh
   * connection with a list of {@link com.helger.jsch.tunnel.Tunnel Tunnel's}.
   *
   * @param aSessionFactory
   *        The sessionFactory
   * @param aTunnels
   *        The tunnels
   */
  public TunnelConnection (final ISessionFactory aSessionFactory, final Tunnel... aTunnels)
  {
    this (aSessionFactory, Arrays.asList (aTunnels));
  }

  /**
   * Creates a TunnelConnection using the the <code>sessionFactory</code> to obtain its ssh
   * connection with a list of {@link com.helger.jsch.tunnel.Tunnel Tunnel's}.
   *
   * @param aSessionFactory
   *        The sessionFactory
   * @param aTunnels
   *        The tunnels
   */
  public TunnelConnection (final ISessionFactory aSessionFactory, final List <Tunnel> aTunnels)
  {
    m_aSessionFactory = aSessionFactory;
    m_aTunnels = aTunnels;
    m_aTunnelsByDestination = new CommonsHashMap <> ();

    for (final Tunnel aTunnel : aTunnels)
      m_aTunnelsByDestination.put (_hostnamePortKey (aTunnel), aTunnel);
  }

  /**
   * Closes the underlying ssh session causing all tunnels to be closed.
   */
  public void close () throws IOException
  {
    if (m_aSession != null && m_aSession.isConnected ())
    {
      m_aSession.disconnect ();
    }
    m_aSession = null;

    // unnecessary, but seems right to undo what we did
    for (final Tunnel aTunnel : m_aTunnels)
    {
      aTunnel.setAssignedLocalPort (0);
    }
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
   */
  @Nullable
  public Tunnel getTunnel (final String sDestinationHostname, final int nDestinationPort)
  {
    return m_aTunnelsByDestination.get (_hostnamePortKey (sDestinationHostname, nDestinationPort));
  }

  /**
   * Returns true if the underlying ssh session is open.
   *
   * @return True if the underlying ssh session is open
   */
  public boolean isOpen ()
  {
    return m_aSession != null && m_aSession.isConnected ();
  }

  /**
   * Opens a session and connects all of the tunnels.
   *
   * @throws JSchException
   *         If unable to connect
   */
  public void open () throws JSchException
  {
    if (isOpen ())
      return;

    m_aSession = m_aSessionFactory.createSession ();
    if (!m_aSession.isConnected ())
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Connecting JSCH session");
      m_aSession.connect ();
    }

    for (final Tunnel aTunnel : m_aTunnels)
    {
      int nAssignedPort = 0;
      if (aTunnel.getLocalAlias () == null)
      {
        nAssignedPort = m_aSession.setPortForwardingL (aTunnel.getLocalPort (),
                                                       aTunnel.getDestinationHostname (),
                                                       aTunnel.getDestinationPort ());
      }
      else
      {
        nAssignedPort = m_aSession.setPortForwardingL (aTunnel.getLocalAlias (),
                                                       aTunnel.getLocalPort (),
                                                       aTunnel.getDestinationHostname (),
                                                       aTunnel.getDestinationPort ());
      }
      aTunnel.setAssignedLocalPort (nAssignedPort);
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Added SSH tunnel " + getAsString ());
    }
    LOGGER.info ("Forwarding " + getAsString ());
  }

  /**
   * Closes, and re-opens the session and all its tunnels. Effectively calls {@link #close()}
   * followed by a call to {@link #open()}.
   *
   * @throws JSchException
   *         If unable to connect
   */
  public void reopen () throws JSchException
  {
    StreamHelper.close (this);
    open ();
  }

  @NonNull
  @Nonempty
  public String getAsString ()
  {
    final StringBuilder aSB = new StringBuilder (m_aSessionFactory.getAsString ());
    for (final Tunnel aTunnel : m_aTunnels)
      aSB.append (" -L ").append (aTunnel);
    return aSB.toString ();
  }
}
