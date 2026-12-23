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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.CodingStyleguideUnaware;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.CGlobal;
import com.helger.base.array.ArrayHelper;
import com.helger.base.charset.CharsetHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.http.EHttpMethod;
import com.helger.mime.CMimeType;

import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

@NotThreadSafe
public class LoggingHttpServletRequestWrapper extends HttpServletRequestWrapper
{
  /**
   * The default maximum number of request body bytes that are buffered in memory for logging.
   *
   * @since 11.5.0
   */
  public static final int DEFAULT_MAX_BUFFERED_CONTENT_SIZE = CGlobal.BYTES_PER_MEGABYTE;

  private static final String FORM_CONTENT_TYPE = CMimeType.APPLICATION_X_WWW_FORM_URLENCODED.getAsString ();
  private static final String METHOD_POST = EHttpMethod.POST.getName ();

  private final int m_nMaxBufferedContentSize;
  private byte [] m_aContent;
  private ServletInputStream m_aRemainingIS;
  @CodingStyleguideUnaware
  private final Map <String, String []> m_aParameterMap;
  private final HttpServletRequest m_aDelegate;

  public LoggingHttpServletRequestWrapper (@NonNull final HttpServletRequest aRequest)
  {
    this (aRequest, DEFAULT_MAX_BUFFERED_CONTENT_SIZE);
  }

  /**
   * Constructor
   *
   * @param aRequest
   *        The request to wrap. May not be <code>null</code>.
   * @param nMaxBufferedContentSize
   *        The maximum number of request body bytes to buffer in memory for logging. Must be &gt; 0.
   *        The remaining body is not logged, but still passed on unmodified.
   * @since 11.5.0
   */
  public LoggingHttpServletRequestWrapper (@NonNull final HttpServletRequest aRequest,
                                           final int nMaxBufferedContentSize)
  {
    super (aRequest);
    ValueEnforcer.isBetweenInclusive (nMaxBufferedContentSize,
                                      "MaxBufferedContentSize",
                                      1,
                                      Integer.MAX_VALUE - 1);
    m_nMaxBufferedContentSize = nMaxBufferedContentSize;
    m_aDelegate = aRequest;
    if (isFormPost ())
      m_aParameterMap = aRequest.getParameterMap ();
    else
      m_aParameterMap = Collections.emptyMap ();
  }

  @Override
  @NonNull
  public ServletInputStream getInputStream () throws IOException
  {
    if (ArrayHelper.isEmpty (m_aContent))
      return m_aDelegate.getInputStream ();

    return new LoggingServletInputStream (m_aContent, m_aRemainingIS);
  }

  @Override
  @NonNull
  public BufferedReader getReader () throws IOException
  {
    if (ArrayHelper.isEmpty (m_aContent))
      return m_aDelegate.getReader ();

    return new BufferedReader (new InputStreamReader (getInputStream (), _getCharset ()));
  }

  @Override
  @Nullable
  public String getParameter (@Nullable final String sName)
  {
    if (ArrayHelper.isEmpty (m_aContent) || m_aParameterMap.isEmpty ())
      return super.getParameter (sName);

    final String [] aValues = m_aParameterMap.get (sName);
    if (aValues != null && aValues.length > 0)
      return aValues[0];
    return null;
  }

  @Override
  @NonNull
  public Map <String, String []> getParameterMap ()
  {
    if (ArrayHelper.isEmpty (m_aContent) || m_aParameterMap.isEmpty ())
      return super.getParameterMap ();

    return m_aParameterMap;
  }

  @Override
  @NonNull
  public Enumeration <String> getParameterNames ()
  {
    if (ArrayHelper.isEmpty (m_aContent) || m_aParameterMap.isEmpty ())
      return super.getParameterNames ();

    return new ParamNameEnumeration (m_aParameterMap.keySet ());
  }

  @Override
  @Nullable
  public String [] getParameterValues (@Nullable final String sName)
  {
    if (ArrayHelper.isEmpty (m_aContent) || m_aParameterMap.isEmpty ())
      return super.getParameterValues (sName);

    return m_aParameterMap.get (sName);
  }

  @NonNull
  private Charset _getCharset ()
  {
    final String sRequestEncoding = m_aDelegate.getCharacterEncoding ();
    return CharsetHelper.getCharsetFromNameOrDefault (sRequestEncoding, StandardCharsets.UTF_8);
  }

  @NonNull
  public String getContent ()
  {
    try
    {
      final String sNormalizedContent;
      if (m_aParameterMap.isEmpty ())
      {
        // Only buffer a limited amount of data to avoid memory exhaustion
        final ServletInputStream aIS = m_aDelegate.getInputStream ();
        m_aContent = aIS.readNBytes (m_nMaxBufferedContentSize + 1);
        if (m_aContent.length > m_nMaxBufferedContentSize)
        {
          // The rest of the body is passed on from the original stream
          m_aRemainingIS = aIS;
          sNormalizedContent = new String (m_aContent, 0, m_nMaxBufferedContentSize, _getCharset ()) +
                               " [TRUNCATED]";
        }
        else
          sNormalizedContent = new String (m_aContent, _getCharset ());
      }
      else
      {
        sNormalizedContent = _getContentFromParameterMap (m_aParameterMap);
        m_aContent = sNormalizedContent.getBytes (_getCharset ());
      }
      return StringHelper.isEmpty (sNormalizedContent) ? "[EMPTY]" : sNormalizedContent;
    }
    catch (final IOException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  @NonNull
  private static String _getContentFromParameterMap (@NonNull final Map <String, String []> aParameterMap)
  {
    final StringBuilder aSB = new StringBuilder ();
    for (final Map.Entry <String, String []> aEntry : aParameterMap.entrySet ())
      for (final String sValue : aEntry.getValue ())
      {
        if (aSB.length () > 0)
          aSB.append ('&');
        aSB.append (aEntry.getKey ()).append ('=').append (sValue);
      }
    return aSB.toString ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsMap <String, String> getParameters ()
  {
    final ICommonsMap <String, String> ret = new CommonsHashMap <> ();
    for (final Map.Entry <String, String []> aEntry : getParameterMap ().entrySet ())
    {
      final String sKey = aEntry.getKey ();
      final String [] aValues = aEntry.getValue ();
      if (aValues.length == 0)
        ret.put (sKey, "[EMPTY]");
      else
        if (aValues.length == 1)
          ret.put (sKey, aValues[0]);
        else
          ret.put (sKey, Arrays.toString (aValues));
    }
    return ret;
  }

  public boolean isFormPost ()
  {
    final String sContentType = getContentType ();
    return sContentType != null &&
           sContentType.contains (FORM_CONTENT_TYPE) &&
           METHOD_POST.equalsIgnoreCase (getMethod ());
  }

  private static class ParamNameEnumeration implements Enumeration <String>
  {
    private final Iterator <String> m_aIt;

    private ParamNameEnumeration (@Nullable final Set <String> aValues)
    {
      m_aIt = aValues != null ? aValues.iterator () : Collections.emptyIterator ();
    }

    @Override
    public boolean hasMoreElements ()
    {
      return m_aIt.hasNext ();
    }

    @Override
    public String nextElement ()
    {
      return m_aIt.next ();
    }
  }
}
