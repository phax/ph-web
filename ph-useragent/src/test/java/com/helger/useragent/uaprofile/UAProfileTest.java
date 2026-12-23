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

package com.helger.useragent.uaprofile;

import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.unittest.support.TestHelper;

/**
 * Test class for class {@link UAProfile}.
 *
 * @author Philip Helger
 */
public final class UAProfileTest
{
  @Test
  public void testStdMethods ()
  {
    final ICommonsList <String> aURLs = new CommonsArrayList <> ("http://www.ex.com/hw");
    final ICommonsList <String> aOtherURLs = new CommonsArrayList <> ("http://www.ex.com/other");
    final ICommonsMap <Integer, UAProfileDiff> aDiffs = new CommonsHashMap <> ();
    aDiffs.put (Integer.valueOf (1), new UAProfileDiff ("<a/>", null));

    final UAProfile aProfile = new UAProfile (aURLs, null);
    TestHelper.testDefaultImplementationWithEqualContentObject (aProfile, new UAProfile (aURLs, null));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aProfile, new UAProfile (aOtherURLs, null));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aProfile, new UAProfile (aURLs, aDiffs));
    TestHelper.testDefaultImplementationWithDifferentContentObject (aProfile, new UAProfile (null, aDiffs));
  }
}
