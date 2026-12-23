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
package com.helger.network.networkinterface;

import java.net.NetworkInterface;
import java.util.Enumeration;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.CollectionHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsCollection;
import com.helger.collection.hierarchy.IChildrenProvider;

/**
 * Default implementation of {@link IChildrenProvider} for {@link NetworkInterface}.
 *
 * @author Philip Helger
 */
@Immutable
public class ChildrenProviderNetworkInterface implements IChildrenProvider <NetworkInterface>
{
  @Override
  public boolean hasChildren (@NonNull final NetworkInterface aCurrent)
  {
    return aCurrent.getSubInterfaces ().hasMoreElements ();
  }

  @Nonnegative
  public int getChildCount (@NonNull final NetworkInterface aCurrent)
  {
    return CollectionHelper.getSize (aCurrent.getSubInterfaces ());
  }

  @Nullable
  @ReturnsMutableCopy
  public ICommonsCollection <NetworkInterface> getAllChildren (@NonNull final NetworkInterface aCurrent)
  {
    final Enumeration <NetworkInterface> aSubIFs = aCurrent.getSubInterfaces ();
    return aSubIFs.hasMoreElements () ? new CommonsArrayList <> (aSubIFs) : null;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).getToString ();
  }
}
