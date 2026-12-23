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
package com.helger.xservlet.handler;

import java.io.IOException;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.http.CHttpHeader;
import com.helger.http.EHttpMethod;
import com.helger.http.EHttpVersion;
import com.helger.web.scope.IRequestWebScope;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Called by the server (via the <code>service</code> method) to allow a servlet to handle a OPTIONS
 * request. An OPTIONS request returns the allowed HTTP methods supported by the servlet in the
 * ALLOW HTTP response header.
 *
 * @author Philip Helger
 * @since 9.0.0
 */
@Immutable
public class XServletHandlerOPTIONS implements IXServletHandler
{
  private final Supplier <String> m_aAllowProvider;

  /**
   * Constructor
   *
   * @param aAllowProvider
   *        The supplier to use. Must be a supplier, because the underlying "Allow" string can
   *        change at runtime!
   */
  public XServletHandlerOPTIONS (@NonNull final Supplier <String> aAllowProvider)
  {
    m_aAllowProvider = ValueEnforcer.notNull (aAllowProvider, "AllowProvider");
  }

  /**
   * @return The value supplier passed in the constructor.
   * @since 9.3.2
   */
  @NonNull
  public final Supplier <String> getAllowValueProvider ()
  {
    return m_aAllowProvider;
  }

  public void onRequest (@NonNull final HttpServletRequest aHttpRequest,
                         @NonNull final HttpServletResponse aHttpResponse,
                         @NonNull final EHttpVersion eHTTPVersion,
                         @NonNull final EHttpMethod eHTTPMethod,
                         @NonNull final IRequestWebScope aRequestScope) throws ServletException, IOException
  {
    // Build Allow response header - that's it
    aHttpResponse.setHeader (CHttpHeader.ALLOW, m_aAllowProvider.get ());
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).getToString ();
  }
}
