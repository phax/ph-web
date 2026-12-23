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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.jsch.session.DefaultSessionFactory;
import com.jcraft.jsch.JSchException;

public final class TunnelConnectionManagerTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (TunnelConnectionManagerTest.class);

  @Test
  public void testGetTunnel ()
  {
    try (final TunnelConnectionManager aManager = new TunnelConnectionManager (new DefaultSessionFactory ()))
    {
      assertNotNull (aManager);

      final List <String> aPathAndSpecList = new ArrayList <> ();
      aPathAndSpecList.add ("joe@crabshack|crab:10:imitationcrab:20");
      aPathAndSpecList.add ("bob@redlobster|lobster:15:tail:20");
      try
      {
        aManager.setTunnelConnections (aPathAndSpecList);
      }
      catch (final JSchException ex)
      {
        LOGGER.info ("unable to set pathAndSpecList: ", ex);
        fail ("unable to setPathAndSpecList: " + ex.getMessage ());
      }

      Tunnel aTunnel = aManager.getTunnel ("imitationcrab", 20);
      assertEquals ("crab", aTunnel.getLocalAlias ());
      assertEquals (10, aTunnel.getLocalPort ());
      aTunnel = aManager.getTunnel ("tail", 20);
      assertEquals ("lobster", aTunnel.getLocalAlias ());
      assertEquals (15, aTunnel.getLocalPort ());
    }
    catch (final JSchException ex)
    {
      LOGGER.info ("unable to create TunnelConnectionManager: ", ex);
      fail ("unable to create TunnelConnectionManager: " + ex.getMessage ());
    }
  }
}
