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
package com.helger.jsch.scp;

import java.io.IOException;
import java.io.OutputStream;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;

/**
 * Based upon information found
 * <a href="https://blogs.oracle.com/janp/entry/how_the_scp_protocol_works" >here</a>.
 *
 * @author ltheisen
 */
@NotThreadSafe
public class ScpOutputStream extends OutputStream
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ScpOutputStream.class);

  private final ScpConnection m_aConnection;
  private OutputStream m_aOS;

  public ScpOutputStream (@NonNull final ISessionFactory aSessionFactory,
                          final String sPath,
                          @Nullable final ECopyMode eCopyMode) throws JSchException, IOException
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Opening ScpOutputStream to " + aSessionFactory.getAsString () + " " + sPath);
    m_aConnection = new ScpConnection (aSessionFactory, sPath, EScpMode.TO, eCopyMode);
  }

  @Override
  public void close () throws IOException
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Closing ScpOutputStream");
    m_aConnection.close ();
    m_aOS = null;
  }

  public void closeEntry () throws IOException
  {
    m_aConnection.closeEntry ();
    m_aOS = null;
  }

  public void putNextEntry (final String sName) throws IOException
  {
    m_aConnection.putNextEntry (ScpEntry.newDirectory (sName));
    m_aOS = m_aConnection.getCurrentOuputStream ();
  }

  public void putNextEntry (final String sName, final long nSize) throws IOException
  {
    m_aConnection.putNextEntry (ScpEntry.newFile (sName, nSize));
    m_aOS = m_aConnection.getCurrentOuputStream ();
  }

  public void putNextEntry (@NonNull final ScpEntry aEntry) throws IOException
  {
    m_aConnection.putNextEntry (aEntry);
    m_aOS = m_aConnection.getCurrentOuputStream ();
  }

  @Override
  public void write (final int nByte) throws IOException
  {
    if (m_aOS == null)
      throw new IllegalStateException ("no current entry, cannot write");
    m_aOS.write (nByte);
  }

  @Override
  public void write (final byte [] aBuf, final int nOfs, final int nLen) throws IOException
  {
    if (m_aOS == null)
      throw new IllegalStateException ("no current entry, cannot write");
    m_aOS.write (aBuf, nOfs, nLen);
  }
}
