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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.io.stream.StreamHelper;
import com.helger.io.file.FileOperationManager;
import com.helger.io.file.SimpleFileIO;

public final class ScpFileTest extends AbstractScpTestBase
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ScpFileTest.class);

  private File m_aDir;
  private final String m_sExpected = "Oh well, lets just use a different string...";
  private File m_aFile;
  private String m_sFilename;
  private String m_sRootDir;

  @After
  public void after ()
  {
    FileOperationManager.INSTANCE.deleteFileIfExisting (m_aFile);
    FileOperationManager.INSTANCE.deleteDirIfExisting (m_aDir);
  }

  @Before
  public void before ()
  {
    m_sRootDir = UUID.randomUUID ().toString ();

    m_aDir = new File (s_sFileSystemPath, m_sRootDir);
    assertTrue (m_aDir.mkdirs ());
    LOGGER.info ((m_aDir.exists () ? "successfully created" : "failed to create") + " dir " + m_aDir);
    m_sFilename = UUID.randomUUID ().toString () + ".txt";
    m_aFile = new File (m_aDir, m_sFilename);
  }

  @Test
  public void testCopyFromFile ()
  {
    final String sToFilename = "actual.txt";
    final File aToFile = new File (m_aDir, sToFilename);
    try
    {
      SimpleFileIO.writeFile (m_aFile, m_sExpected, StandardCharsets.UTF_8);
      final ScpFile aTo = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, sToFilename);
      aTo.copyFrom (m_aFile);
      final String sActual = SimpleFileIO.getFileAsString (aToFile, StandardCharsets.UTF_8);
      assertEquals (m_sExpected, sActual);
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for " + m_sFilename, ex);
      fail (ex.getMessage ());
    }
    finally
    {
      FileOperationManager.INSTANCE.deleteFileIfExisting (aToFile);
    }
  }

  @Test
  public void testCopyToFile ()
  {
    final String sFromFilename = "expected.txt";
    final File aFromFile = new File (m_aDir, sFromFilename);
    try
    {
      SimpleFileIO.writeFile (aFromFile, m_sExpected, StandardCharsets.UTF_8);
      final ScpFile aFrom = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, sFromFilename);
      aFrom.copyTo (m_aFile);
      final String sActual = SimpleFileIO.getFileAsString (m_aFile, StandardCharsets.UTF_8);
      assertEquals (m_sExpected, sActual);
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for " + m_sFilename, ex);
      fail (ex.getMessage ());
    }
    finally
    {
      FileOperationManager.INSTANCE.deleteFileIfExisting (aFromFile);
    }
  }

  @Test
  public void testCopyToScpFile ()
  {
    final String sFromFilename = "expected.txt";
    final File aFromFile = new File (m_aDir, sFromFilename);
    try
    {
      SimpleFileIO.writeFile (aFromFile, m_sExpected, StandardCharsets.UTF_8);
      final ScpFile aFrom = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, sFromFilename);
      final ScpFile aTo = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, m_sFilename);
      aFrom.copyTo (aTo);
      final String sActual = SimpleFileIO.getFileAsString (m_aFile, StandardCharsets.UTF_8);
      assertEquals (m_sExpected, sActual);
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for" + m_sFilename, ex);
      fail (ex.getMessage ());
    }
    finally
    {
      FileOperationManager.INSTANCE.deleteFileIfExisting (aFromFile);
    }
  }

  @Test
  public void testGetInputStream ()
  {
    try
    {
      SimpleFileIO.writeFile (m_aFile, m_sExpected, StandardCharsets.UTF_8);
      final ScpFile aScpFile = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, m_sFilename);
      try (ScpFileInputStream aIS = aScpFile.getInputStream ())
      {
        final String sActual = StreamHelper.getAllBytesAsString (aIS, StandardCharsets.UTF_8);

        assertEquals (m_sExpected, sActual);
      }
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for " + m_sFilename, ex);
      fail (ex.getMessage ());
    }
  }

  @Test
  public void testGetOutputStream ()
  {
    try
    {
      final ScpFile aScpFile = ScpFile.forUnix (s_aSessionFactory, s_sScpPath, m_sRootDir, m_sFilename);
      try (ScpFileOutputStream aOS = aScpFile.getOutputStream (m_sExpected.length ()))
      {
        StreamHelper.writeStream (aOS, m_sExpected, StandardCharsets.UTF_8);
      }

      final String sActual = SimpleFileIO.getFileAsString (m_aFile, StandardCharsets.UTF_8);
      assertEquals (m_sExpected, sActual);
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed for " + m_sFilename, ex);
      fail (ex.getMessage ());
    }
  }
}
