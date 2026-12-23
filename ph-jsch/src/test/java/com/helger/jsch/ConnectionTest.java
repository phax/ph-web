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
package com.helger.jsch;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Ignore;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.rt.NonBlockingProperties;
import com.helger.jsch.session.DefaultSessionFactory;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.UIKeyboardInteractive;
import com.jcraft.jsch.UserInfo;

public final class ConnectionTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ConnectionTest.class);

  private static String s_sUsername;
  private static String s_sCorrectPassword;
  private static String s_sIncorrectPassword;

  @BeforeClass
  public static void initializeClass ()
  {
    final NonBlockingProperties aProperties = JSchTestHelper.loadTestConfig ();
    Assume.assumeNotNull (aProperties);

    s_sUsername = aProperties.getProperty ("scp.out.test.username");
    s_sCorrectPassword = aProperties.getProperty ("scp.out.test.password");
    s_sIncorrectPassword = s_sCorrectPassword == null ? null : s_sCorrectPassword + ".";
  }

  private ISessionFactory _getKeyboardInteractiveAuthenticatingSessionFactory (final String sPassword)
  {
    final DefaultSessionFactory aDefaultSessionFactory = JSchTestHelper.createSessionFactoryFromConfig ();
    aDefaultSessionFactory.setConfig ("PreferredAuthentications", "keyboard-interactive");
    aDefaultSessionFactory.setUserInfo (new MockUserInfo (sPassword));
    return aDefaultSessionFactory;
  }

  private ISessionFactory _getPasswordAuthenticatingSessionFactory (final String sPassword)
  {
    final DefaultSessionFactory aDefaultSessionFactory = JSchTestHelper.createSessionFactoryFromConfig ();
    aDefaultSessionFactory.setConfig ("PreferredAuthentications", "password");
    aDefaultSessionFactory.setPassword (sPassword);
    return aDefaultSessionFactory;
  }

  private void _testKeyboardInteractiveConnectionWithPassword (final String sPassword) throws Exception
  {
    Session aSession = null;
    try
    {
      aSession = _getKeyboardInteractiveAuthenticatingSessionFactory (sPassword).createSession ();
      if (!aSession.isConnected ())
        aSession.connect ();
    }
    finally
    {
      if (aSession != null)
      {
        aSession.disconnect ();
      }
    }
  }

  private void _testPasswordConnectionWithPassword (final String sPassword) throws Exception
  {
    Session aSession = null;
    try
    {
      aSession = _getPasswordAuthenticatingSessionFactory (sPassword).createSession ();
      if (!aSession.isConnected ())
        aSession.connect ();
    }
    finally
    {
      if (aSession != null)
      {
        aSession.disconnect ();
      }
    }
  }

  @Ignore
  @Test
  public void testKeyboardInteractiveConnectionWithCorrectPassword ()
  {
    // Doesnt seem to work with cygwin
    Assume.assumeNotNull (s_sUsername, s_sCorrectPassword);
    try
    {
      _testKeyboardInteractiveConnectionWithPassword (s_sCorrectPassword);
    }
    catch (final Exception ex)
    {
      fail (ex.getMessage ());
    }
  }

  @Ignore
  @Test
  public void testKeyboardInteractiveConnectionWithIncorrectPassword ()
  {
    // Doesnt seem to work with cygwin
    Assume.assumeNotNull (s_sUsername, s_sIncorrectPassword);
    try
    {
      _testKeyboardInteractiveConnectionWithPassword (s_sIncorrectPassword);
    }
    catch (final JSchException ex)
    {
      assertEquals ("Auth fail", ex.getMessage ());
    }
    catch (final Exception ex)
    {
      fail ("Unexpected exception: " + ex.getMessage ());
    }
  }

  @Test
  public void testPasswordConnectionWithCorrectPassword ()
  {
    Assume.assumeNotNull (s_sUsername, s_sCorrectPassword);
    try
    {
      _testPasswordConnectionWithPassword (s_sCorrectPassword);
    }
    catch (final Exception ex)
    {
      fail (ex.getMessage ());
    }
  }

  @Test
  public void testPasswordConnectionWithIncorrectPassword ()
  {
    Assume.assumeNotNull (s_sUsername, s_sIncorrectPassword);
    try
    {
      _testPasswordConnectionWithPassword (s_sIncorrectPassword);
    }
    catch (final JSchException ex)
    {
      assertEquals ("Auth fail", ex.getMessage ());
    }
    catch (final Exception ex)
    {
      fail ("Unexpected exception: " + ex.getMessage ());
    }
  }

  private static final class MockUserInfo implements UserInfo, UIKeyboardInteractive
  {
    private final String m_sPassword;

    public MockUserInfo (final String sPassword)
    {
      m_sPassword = sPassword;
    }

    @Override
    public String [] promptKeyboardInteractive (final String sDestination,
                                                final String sName,
                                                final String sInstruction,
                                                final String [] aPrompt,
                                                final boolean [] aEcho)
    {
      LOGGER.info ("getPassphrase()");
      return new String [] { m_sPassword };
    }

    @Override
    public String getPassphrase ()
    {
      LOGGER.info ("getPassphrase()");
      return null;
    }

    @Override
    public String getPassword ()
    {
      LOGGER.info ("getPassword()");
      return m_sPassword;
    }

    @Override
    public boolean promptPassword (final String sMessage)
    {
      LOGGER.info ("promptPassword(" + sMessage + ")");
      return false;
    }

    @Override
    public boolean promptPassphrase (final String sMessage)
    {
      LOGGER.info ("promptPassphrase(" + sMessage + ")");
      return false;
    }

    @Override
    public boolean promptYesNo (final String sMessage)
    {
      LOGGER.info ("promptYesNo(" + sMessage + ")");
      return false;
    }

    @Override
    public void showMessage (final String sMessage)
    {
      LOGGER.info ("showMessage(" + sMessage + ")");
    }
  }
}
