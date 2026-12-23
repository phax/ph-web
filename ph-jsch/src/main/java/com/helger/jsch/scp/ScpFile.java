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

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringHelper;
import com.helger.jsch.session.ISessionFactory;
import com.jcraft.jsch.JSchException;

@NotThreadSafe ("The path array is not copied")
public class ScpFile
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ScpFile.class);

  private final EDestinationOS m_eOS;
  private final String [] m_aPath;
  private final ISessionFactory m_aSessionFactory;

  public ScpFile (@NonNull final ISessionFactory aSessionFactory,
                  @NonNull final EDestinationOS eOS,
                  final String... aPath)
  {
    ValueEnforcer.notNull (aSessionFactory, "SessionFactory");
    ValueEnforcer.notNull (eOS, "OS");

    m_aSessionFactory = aSessionFactory;
    m_eOS = eOS;
    m_aPath = aPath;
  }

  public void copyFrom (@NonNull final File aFile) throws IOException, JSchException
  {
    copyFrom (aFile, null);
  }

  public void copyFrom (@NonNull final File aFile, @Nullable final String sMode) throws IOException, JSchException
  {
    try (final FileInputStream aFromIS = new FileInputStream (aFile);
         final ScpFileOutputStream aToOS = sMode == null ? getOutputStream (aFile.length ())
                                                         : getOutputStream (aFile.length (), sMode))
    {
      StreamHelper.copyInputStreamToOutputStream (aFromIS, aToOS);
    }
  }

  public void copyTo (@NonNull final File aFile) throws JSchException, IOException
  {
    try (final ScpFileInputStream aFromIS = getInputStream ())
    {
      final String sName = aFromIS.getName ();
      final String sMode = aFromIS.getMode ();
      File aTargetFile = aFile;
      if (aTargetFile.isDirectory ())
      {
        // The name is provided by the remote server and must not escape the target directory
        if (StringHelper.isEmpty (sName) ||
            ".".equals (sName) ||
            "..".equals (sName) ||
            sName.indexOf ('/') >= 0 ||
            sName.indexOf ('\\') >= 0)
          throw new IOException ("Invalid file name '" + sName + "' received from remote server");
        aTargetFile = new File (aTargetFile, sName);
      }

      try (final FileOutputStream aToOS = new FileOutputStream (aTargetFile))
      {
        StreamHelper.copyInputStreamToOutputStream (aFromIS, aToOS);
      }

      // attempt to set file mode - after the file was created
      final int nUserPerm = Character.getNumericValue (sMode.charAt (1));
      final int nOtherPerm = Character.getNumericValue (sMode.charAt (3));
      if ((nUserPerm & 1) == 1)
      {
        final boolean bOwnerOnly = (nOtherPerm & 1) != 1;
        final boolean bSuccess = aTargetFile.setExecutable (true, bOwnerOnly);
        if (!bSuccess && LOGGER.isDebugEnabled ())
          LOGGER.debug ("Failed to call setExecutable(true, " + bOwnerOnly + ") on " + aTargetFile);
      }
      if ((nUserPerm & 2) == 2)
      {
        final boolean bOwnerOnly = (nOtherPerm & 2) != 2;
        final boolean bSuccess = aTargetFile.setWritable (true, bOwnerOnly);
        if (!bSuccess && LOGGER.isDebugEnabled ())
          LOGGER.debug ("Failed to call setWritable(true, " + bOwnerOnly + ") on " + aTargetFile);
      }
      if ((nUserPerm & 4) == 4)
      {
        final boolean bOwnerOnly = (nOtherPerm & 4) != 4;
        final boolean bSuccess = aTargetFile.setReadable (true, bOwnerOnly);
        if (!bSuccess && LOGGER.isDebugEnabled ())
          LOGGER.debug ("Failed to call setReadable(true, " + bOwnerOnly + ") on " + aTargetFile);
      }
    }
  }

  public void copyTo (@NonNull final ScpFile aFile) throws JSchException, IOException
  {
    try (final ScpFileInputStream aFromIS = getInputStream ())
    {
      final String sMode = aFromIS.getMode ();
      final long nSize = aFromIS.getSize ();
      try (final ScpFileOutputStream aToOS = aFile.getOutputStream (nSize, sMode))
      {
        StreamHelper.copyInputStreamToOutputStream (aFromIS, aToOS);
      }
    }
  }

  @NonNull
  public ScpFileInputStream getInputStream () throws JSchException, IOException
  {
    return new ScpFileInputStream (m_aSessionFactory, getPath ());
  }

  @NonNull
  private ScpFileOutputStream _getOutputStream (final ScpEntry aScpEntry) throws JSchException, IOException
  {
    return new ScpFileOutputStream (m_aSessionFactory, getDirectory (), aScpEntry);
  }

  @NonNull
  public ScpFileOutputStream getOutputStream (final long nSize) throws JSchException, IOException
  {
    return _getOutputStream (ScpEntry.newFile (getFilename (), nSize));
  }

  @NonNull
  public ScpFileOutputStream getOutputStream (final long nSize,
                                              @Nullable final String sMode) throws JSchException, IOException
  {
    return _getOutputStream (ScpEntry.newFile (getFilename (), nSize, sMode));
  }

  @NonNull
  String getDirectory ()
  {
    return m_eOS.joinPath (m_aPath, 0, m_aPath.length - 1);
  }

  String getFilename ()
  {
    return m_aPath[m_aPath.length - 1];
  }

  @NonNull
  String getPath ()
  {
    return m_eOS.joinPath (m_aPath);
  }

  @NonNull
  public static ScpFile forUnix (@NonNull final ISessionFactory aSessionFactory, final String... aPath)
  {
    return new ScpFile (aSessionFactory, EDestinationOS.UNIX, aPath);
  }
}
