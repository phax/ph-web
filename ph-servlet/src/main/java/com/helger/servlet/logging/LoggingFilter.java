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
package com.helger.servlet.logging;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.OverridingMethodsMustInvokeSuper;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.OverrideOnDemand;
import com.helger.base.string.StringHelper;
import com.helger.cache.regex.RegExHelper;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsSet;
import com.helger.servlet.SafeHttpServletRequest;
import com.helger.servlet.filter.AbstractHttpServletFilter;
import com.helger.servlet.request.RequestHelper;
import com.helger.servlet.response.ResponseHelper;

import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@NotThreadSafe
public class LoggingFilter extends AbstractHttpServletFilter
{
  private static final AtomicBoolean ENABLED = new AtomicBoolean (true);

  private Logger m_aLogger = LoggerFactory.getLogger (getClass ());
  private int m_nMaxContentSize = 1024;
  private int m_nMaxBufferedContentSize = LoggingHttpServletRequestWrapper.DEFAULT_MAX_BUFFERED_CONTENT_SIZE;
  private final ICommonsSet <String> m_aExcludedPaths = new CommonsHashSet <> ();
  private String m_sRequestPrefix = "REQUEST: ";
  private String m_sResponsePrefix = "RESPONSE: ";

  public static void setGloballyEnabled (final boolean bEnabled)
  {
    ENABLED.set (bEnabled);
  }

  public static boolean isGloballyEnabled ()
  {
    return ENABLED.get ();
  }

  public LoggingFilter ()
  {}

  @Override
  @OverridingMethodsMustInvokeSuper
  public void init () throws ServletException
  {
    final FilterConfig aFilterConfig = getFilterConfig ();

    final String sLoggerName = aFilterConfig.getInitParameter ("loggerName");
    if (StringHelper.isNotEmpty (sLoggerName))
      m_aLogger = LoggerFactory.getLogger (sLoggerName);

    final String sMaxContentSize = aFilterConfig.getInitParameter ("maxContentSize");
    if (sMaxContentSize != null)
      m_nMaxContentSize = Integer.parseInt (sMaxContentSize);

    final String sMaxBufferedContentSize = aFilterConfig.getInitParameter ("maxBufferedContentSize");
    if (sMaxBufferedContentSize != null)
      m_nMaxBufferedContentSize = Integer.parseInt (sMaxBufferedContentSize);

    final String sExcludedPaths = aFilterConfig.getInitParameter ("excludedPaths");
    if (StringHelper.isNotEmpty (sExcludedPaths))
      m_aExcludedPaths.setAll (RegExHelper.getSplitToArray (sExcludedPaths, "\\s*,\\s*"));

    final String sRequestPrefix = aFilterConfig.getInitParameter ("requestPrefix");
    if (StringHelper.isNotEmpty (sRequestPrefix))
      m_sRequestPrefix = sRequestPrefix;

    final String sResponsePrefix = aFilterConfig.getInitParameter ("responsePrefix");
    if (StringHelper.isNotEmpty (sResponsePrefix))
      m_sResponsePrefix = sResponsePrefix;
  }

  @NonNull
  @OverrideOnDemand
  protected String getRequestDescription (@NonNull final LoggingHttpServletRequestWrapper aRequestWrapper)
  {
    final SafeHttpServletRequest aSafeHttpRequest = SafeHttpServletRequest.wrap (aRequestWrapper);
    final LoggingRequest aLoggingRequest = new LoggingRequest ();
    aLoggingRequest.setSender (aSafeHttpRequest.getRemoteAddr ());
    aLoggingRequest.setMethod (aSafeHttpRequest.getMethod ());
    aLoggingRequest.setPath (aSafeHttpRequest.getRequestURI ());
    aLoggingRequest.setParams (aRequestWrapper.isFormPost () ? null : aRequestWrapper.getParameters ());
    // Don't log credentials or session cookies
    aLoggingRequest.setHeaders (SensitiveHeaderHelper.getMaskedHeaderMap (RequestHelper.getRequestHeaderMap (aRequestWrapper)));
    final String sContent = aRequestWrapper.getContent ();
    if (m_aLogger.isTraceEnabled () || m_nMaxContentSize <= 0)
    {
      aLoggingRequest.setBody (sContent);
    }
    else
    {
      aLoggingRequest.setBody (sContent.substring (0, Math.min (sContent.length (), m_nMaxContentSize)));
    }
    return aLoggingRequest.getAsJson ().getAsJsonString ();
  }

  @NonNull
  @OverrideOnDemand
  protected String getResponseDescription (@NonNull final LoggingHttpServletResponseWrapper aResponseWrapper)
  {
    final LoggingResponse aLoggingResponse = new LoggingResponse ();
    aLoggingResponse.setStatus (aResponseWrapper.getStatus ());
    aLoggingResponse.setHeaders (SensitiveHeaderHelper.getMaskedHeaderMap (ResponseHelper.getResponseHeaderMap (aResponseWrapper)));
    final String sContent = aResponseWrapper.getContentAsString ();
    if (m_aLogger.isTraceEnabled () || m_nMaxContentSize <= 0)
    {
      aLoggingResponse.setBody (sContent);
    }
    else
    {
      aLoggingResponse.setBody (sContent.substring (0, Math.min (sContent.length (), m_nMaxContentSize)));
    }
    return aLoggingResponse.getAsJson ().getAsJsonString ();
  }

  /**
   * Check if this request should be logged or not.
   *
   * @param aHttpRequest
   *        Current HTTP servlet request. Never <code>null</code>.
   * @param aHttpResponse
   *        Current HTTP servlet response. Never <code>null</code>.
   * @return <code>true</code> to log, <code>false</code> to not log the request
   */
  @OverrideOnDemand
  protected boolean isLogRequest (@NonNull final HttpServletRequest aHttpRequest,
                                  @NonNull final HttpServletResponse aHttpResponse)
  {
    boolean bLog = isGloballyEnabled ();
    if (bLog)
    {
      // Check for excluded path
      final String sRequestURI = SafeHttpServletRequest.wrap (aHttpRequest).getRequestURI ();
      for (final String sExcludedPath : m_aExcludedPaths)
        if (sRequestURI.startsWith (sExcludedPath))
        {
          bLog = false;
          break;
        }
    }
    return bLog;
  }

  @Override
  public void doHttpFilter (@NonNull final HttpServletRequest aHttpRequest,
                            @NonNull final HttpServletResponse aHttpResponse,
                            @NonNull final FilterChain aFilterChain) throws IOException, ServletException
  {
    if (isLogRequest (aHttpRequest, aHttpResponse))
    {
      final LoggingHttpServletRequestWrapper aRequestWrapper = new LoggingHttpServletRequestWrapper (aHttpRequest,
                                                                                                     m_nMaxBufferedContentSize);
      final LoggingHttpServletResponseWrapper aResponseWrapper = new LoggingHttpServletResponseWrapper (aHttpResponse);

      m_aLogger.info (m_sRequestPrefix + getRequestDescription (aRequestWrapper));

      aFilterChain.doFilter (aRequestWrapper, aResponseWrapper);

      m_aLogger.info (m_sResponsePrefix + getResponseDescription (aResponseWrapper));

      aResponseWrapper.writeContentTo (aHttpResponse.getOutputStream ());
    }
    else
    {
      aFilterChain.doFilter (aHttpRequest, aHttpResponse);
    }
  }
}
