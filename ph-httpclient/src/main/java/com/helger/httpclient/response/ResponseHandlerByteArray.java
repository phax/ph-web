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
package com.helger.httpclient.response;

import java.io.IOException;

import org.apache.hc.core5.http.ClassicHttpResponse;
import org.apache.hc.core5.http.HttpEntity;
import org.apache.hc.core5.http.io.HttpClientResponseHandler;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;

/**
 * Convert a valid HTTP response to a byte array.
 *
 * @author Philip Helger
 */
@Immutable
public class ResponseHandlerByteArray implements HttpClientResponseHandler <byte []>
{
  private final int m_nMaxResponseLength;

  public ResponseHandlerByteArray ()
  {
    this (Integer.MAX_VALUE);
  }

  public ResponseHandlerByteArray (@Nonnegative final int nMaxResponseLength)
  {
    ValueEnforcer.isGT0 (nMaxResponseLength, "MaxResponseLength");
    m_nMaxResponseLength = nMaxResponseLength;
  }

  @Nonnegative
  public final int getMaxResponseLength ()
  {
    return m_nMaxResponseLength;
  }

  public final boolean hasDefaultMaxResponseLength ()
  {
    return m_nMaxResponseLength != Integer.MAX_VALUE;
  }

  @Nullable
  public byte [] handleResponse (@NonNull final ClassicHttpResponse aHttpResponse) throws IOException
  {
    final HttpEntity aEntity = ResponseHandlerHttpEntity.INSTANCE.handleResponse (aHttpResponse);
    if (aEntity == null)
      return null;

    return EntityUtils.toByteArray (aEntity, m_nMaxResponseLength);
  }
}
