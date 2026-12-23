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
package com.helger.xservlet.filter;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.timing.StopWatch;
import com.helger.http.EHttpMethod;
import com.helger.statistics.api.IMutableStatisticsHandlerKeyedTimer;
import com.helger.statistics.impl.StatisticsManager;
import com.helger.web.scope.IRequestWebScope;
import com.helger.xservlet.AbstractXServlet;

/**
 * A special filter that performs timing of servlet execution. Each servlet request requires it's
 * own instance of this class!
 *
 * @author Philip Helger
 * @since 9.0.0
 */
@NotThreadSafe
public final class XServletFilterTimer implements IXServletHighLevelFilter
{
  private final IMutableStatisticsHandlerKeyedTimer m_aTimer;
  private StopWatch m_aSW;

  public XServletFilterTimer (@NonNull final AbstractXServlet aServlet)
  {
    m_aTimer = StatisticsManager.getKeyedTimerHandler (aServlet.getClass ().getName ());
  }

  public void beforeRequest (@NonNull final IRequestWebScope aRequestScope)
  {
    m_aSW = StopWatch.createdStarted ();
  }

  public void afterRequest (@NonNull final IRequestWebScope aRequestScope)
  {
    // Timer per HTTP method
    final EHttpMethod eMethod = aRequestScope.getHttpMethod ();
    if (eMethod != null)
      m_aTimer.addTime (eMethod.getName (), m_aSW.stopAndGetMillis ());
  }
}
