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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.io.stream.StreamHelper;
import com.helger.base.rt.NonBlockingProperties;
import com.helger.jsch.JSchTestHelper;
import com.helger.jsch.session.ISessionFactory;

public final class TunnelConnectionTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (TunnelConnectionTest.class);
  private static ISessionFactory s_aSessionFactory;
  private static NonBlockingProperties s_aProperties;

  private final String m_sExpected = "This will be amazing if it works";
  // Must be a StringBuffer
  private StringBuffer m_aServiceBuffer;
  private final int m_nServicePort = 59703;
  private Thread m_aServiceThread;

  private final ReentrantLock m_aServiceLock = new ReentrantLock ();
  private final Condition m_aServiceBufferReady = m_aServiceLock.newCondition ();
  private final Condition m_aServiceConnectAccepted = m_aServiceLock.newCondition ();
  private final Condition m_aServiceConnected = m_aServiceLock.newCondition ();
  private final Condition m_aServiceReady = m_aServiceLock.newCondition ();
  private final Condition m_aServiceWrittenTo = m_aServiceLock.newCondition ();

  @BeforeClass
  public static void initializeClass ()
  {
    s_aSessionFactory = JSchTestHelper.createSessionFactoryFromConfig (x -> s_aProperties = x);
  }

  @After
  public void afterTest () throws InterruptedException
  {
    m_aServiceThread.join ();
  }

  @Before
  public void beforeTest () throws InterruptedException
  {
    // skip tests if properties not set
    Assume.assumeNotNull (s_aProperties);

    m_aServiceBuffer = new StringBuffer ();
    m_aServiceThread = new Thread (() -> {
      m_aServiceLock.lock ();
      try (final ServerSocket aServerSocket = new ServerSocket (m_nServicePort))
      {
        LOGGER.info ("opening service on port " + m_nServicePort);
        m_aServiceReady.signalAll ();
        m_aServiceConnected.await ();
        LOGGER.info ("waiting for connection");
        try (InputStream aIS = aServerSocket.accept ().getInputStream ())
        {
          m_aServiceConnectAccepted.signalAll ();
          LOGGER.info ("connected, now wait for write");
          m_aServiceWrittenTo.await ();
          LOGGER.info ("accepted connection, now read data");
          final String sData = StreamHelper.getAllBytesAsString (aIS, StandardCharsets.UTF_8);
          LOGGER.info ("read " + sData);
          m_aServiceBuffer.append (sData);
          m_aServiceBufferReady.signalAll ();
        }
      }
      catch (final Exception ex)
      {
        LOGGER.error ("failed to open service on port " + m_nServicePort + ": ", ex);
      }
      finally
      {
        m_aServiceLock.unlock ();
        LOGGER.info ("closing down service on port " + m_nServicePort);
      }
    });
    LOGGER.info ("starting service");
    m_aServiceThread.start ();

    m_aServiceLock.lock ();
    try
    {
      LOGGER.info ("wait for serviceReady");
      m_aServiceReady.await (); // wait for service to open socket
      LOGGER.info ("service is ready now!");
    }
    finally
    {
      m_aServiceLock.unlock ();
    }
  }

  @Test
  public void testService ()
  {
    assertEquals (m_sExpected, _writeToService (m_nServicePort, m_sExpected));
  }

  @Test
  public void testConnection ()
  {
    final int nTunnelPort1 = 59701;
    try (TunnelConnection aTunnelConnection = new TunnelConnection (s_aSessionFactory,
                                                                    new Tunnel (nTunnelPort1, "localhost", m_nServicePort)))
    {
      aTunnelConnection.open ();

      assertEquals (m_sExpected, _writeToService (nTunnelPort1, m_sExpected));
    }
    catch (final Exception ex)
    {
      LOGGER.info ("failed:", ex);
      fail (ex.getMessage ());
    }
  }

  @Test
  public void testDynamicPortConnection ()
  {
    final String sHostname = "localhost";
    try (TunnelConnection aTunnelConnection = new TunnelConnection (s_aSessionFactory,
                                                                    new Tunnel (sHostname, m_nServicePort)))
    {
      aTunnelConnection.open ();

      assertEquals (m_sExpected,
                    _writeToService (aTunnelConnection.getTunnel (sHostname, m_nServicePort).getAssignedLocalPort (),
                                     m_sExpected));
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed:", ex);
      fail (ex.getMessage ());
    }
  }

  private String _writeToService (final int nPort, final String sData)
  {
    m_aServiceLock.lock ();
    try
    {
      LOGGER.info ("connecting to service through port: " + nPort);
      try (final Socket aSocket = new Socket ("localhost", nPort))
      {
        LOGGER.info ("connected");
        m_aServiceConnected.signalAll ();
        m_aServiceConnectAccepted.await ();
        LOGGER.info ("now write to service");

        try (final OutputStream aOS = aSocket.getOutputStream ())
        {
          StreamHelper.writeStream (aOS, sData, StandardCharsets.UTF_8);
        }

        LOGGER.info ("service written to");
        m_aServiceWrittenTo.signalAll ();
        LOGGER.info ("wait for serviceBuffer");
        // wait for buffer to be updated
        m_aServiceBufferReady.await ();
        return m_aServiceBuffer.toString ();
      }
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed:", ex);
      fail (ex.getMessage ());
      return null;
    }
    finally
    {
      m_aServiceLock.unlock ();
      LOGGER.info ("close");
    }
  }
}
