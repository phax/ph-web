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
package com.helger.httpclient;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.base.url.IURLDownloader;
import com.helger.httpclient.response.ResponseHandlerByteArray;

/**
 * Special implementation of {@link IURLDownloader} to download data using Apache HttpClient via GET
 * and the provided {@link HttpClientSettings}.
 *
 * @author Philip Helger
 * @since 10.4.1
 */
@NotThreadSafe
public class HttpClientUrlDownloader implements IURLDownloader
{
  private static final Logger LOGGER = LoggerFactory.getLogger (HttpClientUrlDownloader.class);

  private final HttpClientFactory m_aHCF;

  /**
   * Constructor with {@link HttpClientSettings}
   *
   * @param aHCS
   *        The {@link HttpClientSettings} to use. Must not be <code>null</code>.
   */
  public HttpClientUrlDownloader (@NonNull final HttpClientSettings aHCS)
  {
    this (new HttpClientFactory (aHCS));
  }

  /**
   * Constructor with {@link HttpClientFactory}
   *
   * @param aHCF
   *        The {@link HttpClientFactory} to use. Must not be <code>null</code>.
   */
  public HttpClientUrlDownloader (@NonNull final HttpClientFactory aHCF)
  {
    ValueEnforcer.notNull (aHCF, "HttpClientFactory");
    m_aHCF = aHCF;
  }

  @Nullable
  public byte [] downloadURL (@NonNull @Nonempty final String sURL) throws Exception
  {
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Trying to download via HttpClient from '" + sURL + "'");

    try (final HttpClientManager aHCM = new HttpClientManager (m_aHCF))
    {
      final HttpGet aGet = new HttpGet (sURL);
      return aHCM.execute (aGet, new ResponseHandlerByteArray ());
    }
    catch (final Exception ex)
    {
      LOGGER.error ("Failed to download from '" + sURL + "': " + ex.getClass ().getName () + " - " + ex.getMessage ());
      throw ex;
    }
    finally
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Finished downloading via HttpClient from '" + sURL + "'");
    }
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("HttpClientFactory", m_aHCF).getToString ();
  }
}
