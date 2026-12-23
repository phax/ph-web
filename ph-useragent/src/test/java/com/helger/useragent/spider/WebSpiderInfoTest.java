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

package com.helger.useragent.spider;

import org.junit.Test;

import com.helger.unittest.support.TestHelper;

/**
 * Test class for class {@link WebSpiderInfo}.
 *
 * @author Philip Helger
 */
public final class WebSpiderInfoTest
{
  @Test
  public void testStdMethods ()
  {
    final WebSpiderInfo aInfo = new WebSpiderInfo ("id");
    TestHelper.testDefaultImplementationWithEqualContentObject (aInfo, new WebSpiderInfo ("id"));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aInfo, new WebSpiderInfo ("id2"));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aInfo, new WebSpiderInfo ("id").setName ("name"));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aInfo,
                                                                    new WebSpiderInfo ("id").setType (EWebSpiderType.SEARCHSPIDER));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aInfo, new WebSpiderInfo ("id").setInfo ("info"));
  }
}
