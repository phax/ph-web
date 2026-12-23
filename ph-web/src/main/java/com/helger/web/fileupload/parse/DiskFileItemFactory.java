/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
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
package com.helger.web.fileupload.parse;

import java.io.File;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.VisibleForTesting;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedSet;
import com.helger.io.file.FileIOError;
import com.helger.io.file.FileOperations;
import com.helger.web.fileupload.IFileItemFactory;

/**
 * <p>
 * The default {@link com.helger.web.fileupload.IFileItemFactory} implementation. This
 * implementation creates {@link DiskFileItem} instances which keep their content either in memory,
 * for smaller items, or in a temporary file on disk, for larger items. The size threshold, above
 * which content will be stored on disk, is configurable, as is the directory in which temporary
 * files will be created.
 * </p>
 * <p>
 * If not otherwise configured, the default configuration values are as follows:
 * </p>
 * <ul>
 * <li>Size threshold is 10KB.</li>
 * <li>Repository is the system default temp directory, as returned by
 * <code>System.getProperty("java.io.tmpdir")</code>.</li>
 * </ul>
 * <p>
 * Temporary files, which are created for file items, should be deleted later on.
 * </p>
 *
 * @author <a href="mailto:martinc@apache.org">Martin Cooper</a>
 * @author Philip Helger
 */
@ThreadSafe
public class DiskFileItemFactory implements IFileItemFactory
{
  private static final Logger LOGGER = LoggerFactory.getLogger (DiskFileItemFactory.class);

  protected final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();

  /**
   * The directory in which uploaded files will be stored, if stored on disk.
   */
  private File m_aRepository;

  /**
   * The threshold above which uploads will be stored on disk.
   */
  private final int m_nSizeThreshold;

  /**
   * All temporary files that were not yet deleted. Entries are removed as soon as the file item
   * deletes or moves its temporary file.
   */
  @GuardedBy ("m_aRWLock")
  private final ICommonsOrderedSet <File> m_aTempFiles = new CommonsLinkedHashSet <> ();

  @VisibleForTesting
  public DiskFileItemFactory (@Nonnegative final int nSizeThreshold)
  {
    this (nSizeThreshold, null);
  }

  /**
   * Constructs a preconfigured instance of this class.
   *
   * @param nSizeThreshold
   *        The threshold, in bytes, below which items will be retained in memory and above which
   *        they will be stored as a file.
   * @param aRepository
   *        The data repository, which is the directory in which files will be created, should the
   *        item size exceed the threshold.
   */
  public DiskFileItemFactory (@Nonnegative final int nSizeThreshold, @Nullable final File aRepository)
  {
    ValueEnforcer.isGT0 (nSizeThreshold, "SizeThreshold");

    m_nSizeThreshold = nSizeThreshold;
    setRepository (aRepository);
  }

  public void setRepository (@Nullable final File aRepository)
  {
    m_aRepository = aRepository;
  }

  private void _addTempFile (@NonNull final File aFile)
  {
    m_aRWLock.writeLockedBoolean (() -> m_aTempFiles.add (aFile));
  }

  private void _removeTempFile (@NonNull final File aFile)
  {
    m_aRWLock.writeLockedBoolean (() -> m_aTempFiles.remove (aFile));
  }

  /**
   * Create a new {@link com.helger.web.fileupload.parse.DiskFileItem} instance from the supplied
   * parameters and the local factory configuration.
   *
   * @param sFieldName
   *        The name of the form field.
   * @param sContentType
   *        The content type of the form field.
   * @param bIsFormField
   *        <code>true</code> if this is a plain form field; <code>false</code> otherwise.
   * @param sFileName
   *        The name of the uploaded file, if any, as supplied by the browser or other client.
   * @return The newly created file item.
   */
  @NonNull
  public DiskFileItem createItem (@Nullable final String sFieldName,
                                  @Nullable final String sContentType,
                                  final boolean bIsFormField,
                                  @Nullable final String sFileName)
  {
    final DiskFileItem aFileItem = new DiskFileItem (sFieldName,
                                                     sContentType,
                                                     bIsFormField,
                                                     sFileName,
                                                     m_nSizeThreshold,
                                                     m_aRepository,
                                                     this::_removeTempFile);
    // Add the temp file - may be non-existing if the size is below the
    // threshold
    _addTempFile (aFileItem.getTempFile ());
    return aFileItem;
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <File> getAllTemporaryFiles ()
  {
    return m_aRWLock.readLockedGet (() -> new CommonsArrayList <> (m_aTempFiles));
  }

  public void deleteAllTemporaryFiles ()
  {
    final ICommonsList <File> aTempFiles = m_aRWLock.writeLockedGet (() -> {
      final ICommonsList <File> ret = new CommonsArrayList <> (m_aTempFiles);
      m_aTempFiles.clear ();
      return ret;
    });

    for (final File aTempFile : aTempFiles)
    {
      final FileIOError aIOError = FileOperations.deleteFileIfExisting (aTempFile);
      if (aIOError.isFailure ())
      {
        LOGGER.error ("Failed to delete temporary file " + aTempFile + " with error " + aIOError.toString ());
        _addTempFile (aTempFile);
      }
    }
  }
}
