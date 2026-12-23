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
package com.helger.servlet.io;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.UnsupportedOperation;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;

/**
 * Abstract base class for Servlet 3.1 {@link ServletOutputStream}
 *
 * @author Philip Helger
 */
@NotThreadSafe
public abstract class AbstractServletOutputStream extends ServletOutputStream
{
  @Override
  public boolean isReady ()
  {
    return false;
  }

  @Override
  @UnsupportedOperation
  public void setWriteListener (final WriteListener aWriteListener)
  {
    throw new UnsupportedOperationException ("setWriteListener is not supported!");
  }
}
