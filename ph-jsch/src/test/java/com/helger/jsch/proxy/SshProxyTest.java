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
package com.helger.jsch.proxy;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.io.stream.StreamHelper;
import com.helger.jsch.JSchTestHelper;
import com.helger.jsch.session.DefaultSessionFactory;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.Channel;
import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.Proxy;
import com.jcraft.jsch.Session;

public final class SshProxyTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (SshProxyTest.class);

  private static DefaultSessionFactory s_aSessionFactory;

  private static final String EXPECTED = "there is absolutely no chance this is gonna work!";

  @BeforeClass
  public static void initializeClass ()
  {
    s_aSessionFactory = JSchTestHelper.createSessionFactoryFromConfig ();
  }

  @Test
  public void testSshProxy ()
  {
    final Proxy aProxy = null;
    Session aSession = null;
    Channel aChannel = null;
    try
    {
      final ISessionFactory aProxySessionFactory = s_aSessionFactory.newSessionFactoryBuilder ()
                                                                    .setHostname ("localhost")
                                                                    .setPort (ISessionFactory.SSH_PORT)
                                                                    .build ();
      final ISessionFactory aDestinationSessionFactory = s_aSessionFactory.newSessionFactoryBuilder ()
                                                                          .setProxy (new SshProxy (aProxySessionFactory))
                                                                          .build ();
      aSession = aDestinationSessionFactory.createSession ();
      if (!aSession.isConnected ())
        aSession.connect ();

      aChannel = aSession.openChannel ("exec");
      ((ChannelExec) aChannel).setCommand ("echo " + EXPECTED);
      final InputStream aIS = aChannel.getInputStream ();
      aChannel.connect ();

      // echo adds \n
      assertEquals (EXPECTED + "\n", StreamHelper.getAllBytesAsString (aIS, StandardCharsets.UTF_8));
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for proxy " + aProxy, ex);
      fail (ex.getMessage ());
    }
    finally
    {
      if (aChannel != null && aChannel.isConnected ())
        aChannel.disconnect ();
      if (aSession != null && aSession.isConnected ())
        aSession.disconnect ();
    }
  }
}
