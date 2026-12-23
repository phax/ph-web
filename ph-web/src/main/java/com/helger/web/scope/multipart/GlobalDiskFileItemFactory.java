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
package com.helger.web.scope.multipart;

import java.io.File;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.UsedViaReflection;
import com.helger.base.CGlobal;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.ICommonsList;
import com.helger.scope.IScope;
import com.helger.web.fileupload.IFileItemFactory;
import com.helger.web.fileupload.parse.DiskFileItem;
import com.helger.web.fileupload.parse.DiskFileItemFactory;
import com.helger.web.scope.singleton.AbstractGlobalWebSingleton;

/**
 * Wrapper around a {@link DiskFileItemFactory}, that is correctly cleaning up, when the servlet
 * context is destroyed.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class GlobalDiskFileItemFactory extends AbstractGlobalWebSingleton implements IFileItemFactory
{
  private final DiskFileItemFactory m_aFactory = new DiskFileItemFactory (CGlobal.BYTES_PER_MEGABYTE, null);

  @UsedViaReflection
  @Deprecated (forRemoval = false)
  public GlobalDiskFileItemFactory ()
  {}

  @NonNull
  public static GlobalDiskFileItemFactory getInstance ()
  {
    return getGlobalSingleton (GlobalDiskFileItemFactory.class);
  }

  @Override
  protected void onDestroy (@NonNull final IScope aScopeInDestruction)
  {
    m_aFactory.deleteAllTemporaryFiles ();
  }

  public void setRepository (@Nullable final File aRepository)
  {
    m_aFactory.setRepository (aRepository);
  }

  @NonNull
  public DiskFileItem createItem (final String sFieldName,
                                  @Nullable final String sContentType,
                                  final boolean bIsFormField,
                                  @Nullable final String sFileName)
  {
    return m_aFactory.createItem (sFieldName, sContentType, bIsFormField, sFileName);
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <File> getAllTemporaryFiles ()
  {
    return m_aFactory.getAllTemporaryFiles ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ()).append ("factory", m_aFactory).getToString ();
  }
}
