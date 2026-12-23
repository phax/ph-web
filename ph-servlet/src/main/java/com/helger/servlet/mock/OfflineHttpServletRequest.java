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
package com.helger.servlet.mock;

import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.UnsupportedOperation;
import com.helger.servlet.annotation.IsOffline;

import jakarta.servlet.ServletContext;

/**
 * A special {@link MockHttpServletRequest} that throws {@link UnsupportedOperationException}
 * exceptions for server or path related queries. So it is "offline" only :)
 *
 * @author Philip Helger
 */
@NotThreadSafe
@IsOffline
public class OfflineHttpServletRequest extends MockHttpServletRequest
{
  public OfflineHttpServletRequest ()
  {
    super ();
  }

  public OfflineHttpServletRequest (@Nullable final ServletContext aSC, final boolean bInvokeHttpListeners)
  {
    super (aSC, DEFAULT_METHOD, bInvokeHttpListeners);
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getScheme ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getServerName ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getProtocol ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @UnsupportedOperation
  public int getServerPort ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getMethod ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getPathInfo ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getPathTranslated ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getQueryString ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getRemoteHost ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getRemoteAddr ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getAuthType ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @UnsupportedOperation
  public int getRemotePort ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getRemoteUser ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getContentType ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @UnsupportedOperation
  public int getContentLength ()
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @Nullable
  @UnsupportedOperation
  public String getServletPath ()
  {
    throw new UnsupportedOperationException ();
  }
}
