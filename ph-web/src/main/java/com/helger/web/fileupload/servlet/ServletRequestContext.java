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
package com.helger.web.fileupload.servlet;

import java.io.IOException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.CheckForSigned;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.servlet.SafeHttpServletRequest;
import com.helger.web.fileupload.IRequestContext;

import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;

/**
 * <p>
 * Provides access to the request information needed for a request made to an HTTP servlet.
 * </p>
 *
 * @author <a href="mailto:martinc@apache.org">Martin Cooper</a>
 * @since FileUpload 1.1
 * @version $Id: ServletRequestContext.java 479262 2006-11-26 03:09:24Z niallp $
 */
@NotThreadSafe ("The passed HttpServletRequest is mutable and shared with the caller")
public class ServletRequestContext implements IRequestContext
{
  /**
   * The request for which the context is being provided.
   */
  private final HttpServletRequest m_aHttpRequest;

  /**
   * Construct a context for this request.
   *
   * @param aHttpRequest
   *        The request to which this context applies. May not be <code>null</code>.
   */
  public ServletRequestContext (@NonNull final HttpServletRequest aHttpRequest)
  {
    ValueEnforcer.notNull (aHttpRequest, "HttpRequest");
    m_aHttpRequest = SafeHttpServletRequest.wrap (aHttpRequest);
  }

  @Nullable
  public String getCharacterEncoding ()
  {
    return m_aHttpRequest.getCharacterEncoding ();
  }

  @Nullable
  public String getContentType ()
  {
    return m_aHttpRequest.getContentType ();
  }

  @CheckForSigned
  public long getContentLength ()
  {
    return m_aHttpRequest.getContentLengthLong ();
  }

  @NonNull
  public ServletInputStream getInputStream () throws IOException
  {
    return m_aHttpRequest.getInputStream ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("contentLength", getContentLength ())
                                       .append ("contentType", getContentType ())
                                       .getToString ();
  }
}
