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
import java.io.OutputStream;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.WillNotClose;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.charset.CharsetHelper;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.base.io.stream.StreamHelper;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

@NotThreadSafe
public class LoggingHttpServletResponseWrapper extends HttpServletResponseWrapper
{
  private final LoggingServletOutpuStream m_aOS = new LoggingServletOutpuStream ();
  private final HttpServletResponse m_aDelegate;
  private PrintWriter m_aWriter;

  public LoggingHttpServletResponseWrapper (@NonNull final HttpServletResponse aDelegate)
  {
    super (aDelegate);
    m_aDelegate = aDelegate;
  }

  @Override
  @NonNull
  public ServletOutputStream getOutputStream () throws IOException
  {
    return m_aOS;
  }

  @Override
  @NonNull
  public PrintWriter getWriter () throws IOException
  {
    // Use the same writer for all calls, so that it can be flushed before the content is read
    if (m_aWriter == null)
      m_aWriter = new PrintWriter (StreamHelper.createWriter (m_aOS.m_aBAOS, _getCharset ()));
    return m_aWriter;
  }

  @NonNull
  private Charset _getCharset ()
  {
    final String sResponseEncoding = m_aDelegate.getCharacterEncoding ();
    return CharsetHelper.getCharsetFromNameOrDefault (sResponseEncoding, StandardCharsets.UTF_8);
  }

  private void _flushWriter ()
  {
    if (m_aWriter != null)
      m_aWriter.flush ();
  }

  @NonNull
  public String getContentAsString ()
  {
    _flushWriter ();
    return m_aOS.m_aBAOS.getAsString (_getCharset ());
  }

  @NonNull
  @ReturnsMutableCopy
  public byte [] getContentAsBytes ()
  {
    _flushWriter ();
    return m_aOS.m_aBAOS.toByteArray ();
  }

  public void writeContentTo (@NonNull @WillNotClose final OutputStream aOS) throws IOException
  {
    _flushWriter ();
    if (!m_aDelegate.isCommitted () && m_aOS.m_aBAOS.isNotEmpty ())
      m_aOS.m_aBAOS.writeTo (aOS);
  }

  private static class LoggingServletOutpuStream extends ServletOutputStream
  {
    private final NonBlockingByteArrayOutputStream m_aBAOS = new NonBlockingByteArrayOutputStream ();

    @Override
    public boolean isReady ()
    {
      return true;
    }

    @Override
    public void setWriteListener (final WriteListener writeListener)
    {}

    @Override
    public void write (final int b) throws IOException
    {
      m_aBAOS.write (b);
    }

    @Override
    public void write (final byte [] b) throws IOException
    {
      m_aBAOS.write (b);
    }

    @Override
    public void write (final byte [] b, final int nOfs, final int nLen) throws IOException
    {
      m_aBAOS.write (b, nOfs, nLen);
    }
  }
}
