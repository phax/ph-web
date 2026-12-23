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

import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.NonNull;
import org.junit.After;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.io.stream.StreamHelper;
import com.helger.base.string.StringImplode;
import com.helger.io.file.FileOperationManager;
import com.helger.io.file.SimpleFileIO;
import com.jcraft.jsch.Session;

public final class ScpStreamTest extends AbstractScpTestBase
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ScpStreamTest.class);

  private File m_aDir1;
  private String m_sDir1Name;
  private File m_aDir2;
  private String m_sDir2Name;
  private final String m_sExpected1 = "This is a test";
  private final String m_sExpected2 = "This is only a test";
  private final String m_sExpected3 = "Of the Emergency Broadcast System";
  private File m_aFile1;
  private String m_sFile1Name;
  private File m_aFile2;
  private String m_sFile2Name;
  private File m_aFile3;
  private String m_sFile3Name;
  private Session m_aSession;

  @After
  public void after ()
  {
    if (m_aSession != null && m_aSession.isConnected ())
    {
      m_aSession.disconnect ();
    }

    FileOperationManager.INSTANCE.deleteFileIfExisting (m_aFile3);
    FileOperationManager.INSTANCE.deleteFileIfExisting (m_aFile2);
    FileOperationManager.INSTANCE.deleteFileIfExisting (m_aFile1);
    FileOperationManager.INSTANCE.deleteDirIfExisting (m_aDir2);
    FileOperationManager.INSTANCE.deleteDirIfExisting (m_aDir1);
  }

  @Before
  public void before ()
  {
    m_sDir1Name = UUID.randomUUID ().toString ();
    m_sDir2Name = "dir";

    m_aDir1 = new File (s_sFileSystemPath, m_sDir1Name);
    m_aDir2 = new File (m_aDir1, m_sDir2Name);
    assertTrue (m_aDir2.mkdirs ());
    LOGGER.info ((m_aDir2.exists () ? "successfully" : "failed to") + " created dir " + m_aDir2);

    m_sFile1Name = "file1.txt";
    m_aFile1 = new File (m_aDir1, m_sFile1Name);
    m_sFile2Name = "file2.txt";
    m_aFile2 = new File (m_aDir2, m_sFile2Name);
    m_sFile3Name = "file3.txt";
    m_aFile3 = new File (m_aDir1, m_sFile3Name);

    try
    {
      m_aSession = s_aSessionFactory.createSession ();
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed to initialize session from factory " + s_aSessionFactory.getAsString (), ex);
      fail (ex.getMessage ());
    }
  }

  private static String _joinPath (final List <String> aDirs, final String sFile)
  {
    final int nFileIndex = aDirs.size ();
    final String [] aParts = aDirs.toArray (new String [nFileIndex + 1]);
    aParts[nFileIndex] = sFile;
    return _joinPath (aParts);
  }

  @NonNull
  private static String _joinPath (final String... aParts)
  {
    return StringImplode.imploder ().source (aParts).separator ('/').build ();
  }

  @Test
  public void testInputStream ()
  {
    SimpleFileIO.writeFile (m_aFile1, m_sExpected1, StandardCharsets.UTF_8);
    SimpleFileIO.writeFile (m_aFile2, m_sExpected2, StandardCharsets.UTF_8);
    SimpleFileIO.writeFile (m_aFile3, m_sExpected3, StandardCharsets.UTF_8);

    try (ScpInputStream aIS = new ScpInputStream (s_aSessionFactory,
                                                  _joinPath (s_sScpPath, m_sDir1Name, "*"),
                                                  ECopyMode.RECURSIVE))
    {
      final Map <String, String> aFileNameToContents = new HashMap <> ();
      final List <String> aDirs = new ArrayList <> ();
      while (true)
      {
        final ScpEntry aEntry = aIS.getNextEntry ();
        if (aEntry == null)
          break;
        if (aEntry.isDirectory ())
        {
          aDirs.add (aEntry.getName ());
        }
        else
          if (aEntry.isEndOfDirectory ())
          {
            aDirs.remove (aDirs.size () - 1);
          }
        if (aEntry.isFile ())
        {
          final String sPath = _joinPath (aDirs, aEntry.getName ());
          final String sData = StreamHelper.getAllBytesAsString (aIS, StandardCharsets.UTF_8);
          aFileNameToContents.put (sPath, sData);
        }
      }

      Assert.assertEquals (m_sExpected1, aFileNameToContents.get (m_sFile1Name));
      Assert.assertEquals (m_sExpected2, aFileNameToContents.get (_joinPath (m_sDir2Name, m_sFile2Name)));
      Assert.assertEquals (m_sExpected3, aFileNameToContents.get (m_sFile3Name));
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed to write to ScpInputStream:", ex);
      Assert.fail (ex.getMessage ());
    }
  }

  @Test
  public void testOutputStream ()
  {
    try (final ScpOutputStream aOS = new ScpOutputStream (s_aSessionFactory,
                                                          _joinPath (s_sScpPath, m_sDir1Name),
                                                          ECopyMode.RECURSIVE))
    {
      aOS.putNextEntry (m_sFile1Name, m_sExpected1.length ());
      aOS.write (m_sExpected1.getBytes (StandardCharsets.UTF_8));
      aOS.closeEntry ();

      aOS.putNextEntry (m_sDir2Name);

      aOS.putNextEntry (m_sFile2Name, m_sExpected2.length ());
      aOS.write (m_sExpected2.getBytes (StandardCharsets.UTF_8));
      aOS.closeEntry ();

      // instead of outputStream.closeEntry() lets try this:
      aOS.putNextEntry (ScpEntry.newEndOfDirectory ());

      aOS.putNextEntry (m_sFile3Name, m_sExpected3.length ());
      aOS.write (m_sExpected3.getBytes (StandardCharsets.UTF_8));
      aOS.closeEntry ();
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed to write to ScpOutputStream:", ex);
      Assert.fail (ex.getMessage ());
    }

    try
    {
      Assert.assertTrue (m_aFile1.exists ());
      Assert.assertEquals (m_sExpected1, SimpleFileIO.getFileAsString (m_aFile1, StandardCharsets.UTF_8));
      Assert.assertTrue (m_aFile2.exists ());
      Assert.assertEquals (m_sExpected2, SimpleFileIO.getFileAsString (m_aFile2, StandardCharsets.UTF_8));
      Assert.assertTrue (m_aFile3.exists ());
      Assert.assertEquals (m_sExpected3, SimpleFileIO.getFileAsString (m_aFile3, StandardCharsets.UTF_8));
    }
    catch (final Exception ex)
    {
      LOGGER.error ("failed to read file contents:", ex);
      Assert.fail (ex.getMessage ());
    }
  }
}
