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
package com.helger.web.scope.singleton;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.style.UsedViaReflection;
import com.helger.base.hashcode.HashCodeGenerator;

/**
 * Mock implementation of {@link AbstractRequestWebSingleton}
 *
 * @author Philip Helger
 */
public final class MockRequestWebSingleton extends AbstractRequestWebSingleton
{
  private int m_nCounter = 0;

  @Deprecated (forRemoval = false)
  @UsedViaReflection
  public MockRequestWebSingleton ()
  {}

  @NonNull
  public static MockRequestWebSingleton getInstance ()
  {
    return getRequestSingleton (MockRequestWebSingleton.class);
  }

  public void inc ()
  {
    m_nCounter++;
  }

  public int get ()
  {
    return m_nCounter;
  }

  // For testing!
  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (o == null || !getClass ().equals (o.getClass ()))
      return false;
    return m_nCounter == ((MockRequestWebSingleton) o).m_nCounter;
  }

  @Override
  public int hashCode ()
  {
    return new HashCodeGenerator (this).append (m_nCounter).getHashCode ();
  }
}
