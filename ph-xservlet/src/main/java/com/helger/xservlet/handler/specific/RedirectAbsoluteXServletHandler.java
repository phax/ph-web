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
package com.helger.xservlet.handler.specific;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.log.LogEscapeHelper;
import com.helger.servlet.response.UnifiedResponse;
import com.helger.url.ISimpleURL;
import com.helger.url.URLBuilder;
import com.helger.web.scope.IRequestWebScopeWithoutResponse;
import com.helger.xservlet.handler.simple.IXServletSimpleHandler;

/**
 * An {@link IXServletSimpleHandler} that does a redirect to a fixed URL.
 *
 * @author Philip Helger
 */
@NotThreadSafe ("The passed ISimpleURL may be mutable and is shared with callers")
public class RedirectAbsoluteXServletHandler implements IXServletSimpleHandler
{
  private static final Logger LOGGER = LoggerFactory.getLogger (RedirectAbsoluteXServletHandler.class);

  private final ISimpleURL m_aTargetURL;

  /**
   * Constructor.
   *
   * @param aTargetURL
   *        The URL to redirect to. Is interpreted as an absolute URL. May not be <code>null</code>.
   */
  public RedirectAbsoluteXServletHandler (@NonNull final ISimpleURL aTargetURL)
  {
    ValueEnforcer.notNull (aTargetURL, "TargetURL");

    m_aTargetURL = aTargetURL;
  }

  /**
   * @return The target URL as provided in the constructor. Never <code>null</code>.
   * @since 9.3.1
   */
  @NonNull
  @Nonempty
  public final ISimpleURL getTargetURL ()
  {
    return m_aTargetURL;
  }

  public void handleRequest (@NonNull final IRequestWebScopeWithoutResponse aRequestScope,
                             @NonNull final UnifiedResponse aUnifiedResponse) throws Exception
  {
    final URLBuilder aTargetURL = URLBuilder.of (m_aTargetURL);

    // Add all parameters
    for (final var aEntry : aRequestScope.params ().entrySet ())
    {
      final String sKey = aEntry.getKey ();
      final Object aValue = aEntry.getValue ();
      if (aValue instanceof final String sValue)
        aTargetURL.addParam (sKey, sValue);
      else
        if (aValue instanceof final String [] aValues)
          for (final String sValue : aValues)
            aTargetURL.addParam (sKey, sValue);
    }

    final String sRedirectURL = aTargetURL.build ().getAsString ();

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Sending redirect to '" + LogEscapeHelper.getEscaped (sRedirectURL) + "'");

    aUnifiedResponse.setRedirect (sRedirectURL);
  }
}
