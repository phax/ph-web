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

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;

@NotThreadSafe
public class ScpFileOutputStream extends OutputStream
{
  private final ScpOutputStream m_aOS;

  ScpFileOutputStream (@NonNull final ISessionFactory aSessionFactory,
                       final String sDirectory,
                       final ScpEntry aScpEntry) throws JSchException, IOException
  {
    m_aOS = new ScpOutputStream (aSessionFactory, sDirectory, ECopyMode.FILE_ONLY);
    m_aOS.putNextEntry (aScpEntry);
  }

  @Override
  public void close () throws IOException
  {
    try
    {
      m_aOS.closeEntry ();
    }
    finally
    {
      m_aOS.close ();
    }
  }

  @Override
  public void write (final int nByte) throws IOException
  {
    m_aOS.write (nByte);
  }

  @Override
  public void write (final byte [] aBuf, final int nOfs, final int nLen) throws IOException
  {
    m_aOS.write (aBuf, nOfs, nLen);
  }
}
