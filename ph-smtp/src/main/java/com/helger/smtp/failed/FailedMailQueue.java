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
package com.helger.smtp.failed;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.ELockType;
import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.MustBeLocked;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.misc.ChangeNextMajorRelease;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.statistics.api.IMutableStatisticsHandlerCounter;
import com.helger.statistics.impl.StatisticsManager;

/**
 * This is a singleton object that keeps all the mails that could not be send.
 *
 * @author Philip Helger
 */
@ThreadSafe
public class FailedMailQueue
{
  private static final IMutableStatisticsHandlerCounter STATS_COUNTER_ADD = StatisticsManager.getCounterHandler (FailedMailQueue.class.getName () +
                                                                                                                 "$add");
  private static final IMutableStatisticsHandlerCounter STATS_COUNTER_REMOVE = StatisticsManager.getCounterHandler (FailedMailQueue.class.getName () +
                                                                                                                    "$remove");

  protected final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
  @GuardedBy ("m_aRWLock")
  private final ICommonsOrderedMap <String, FailedMailData> m_aMap = new CommonsLinkedHashMap <> ();

  public FailedMailQueue ()
  {}

  @MustBeLocked (ELockType.WRITE)
  protected void internalAdd (@NonNull final FailedMailData aFailedMailData)
  {
    m_aMap.put (aFailedMailData.getID (), aFailedMailData);
    STATS_COUNTER_ADD.increment ();
  }

  @ChangeNextMajorRelease ("Return EChange")
  public void add (@NonNull final FailedMailData aFailedMailData)
  {
    ValueEnforcer.notNull (aFailedMailData, "FailedMailData");

    m_aRWLock.writeLocked (() -> internalAdd (aFailedMailData));
  }

  @Nullable
  @MustBeLocked (ELockType.WRITE)
  protected FailedMailData internalRemove (@Nullable final String sID)
  {
    final FailedMailData ret = m_aMap.remove (sID);
    if (ret != null)
      STATS_COUNTER_REMOVE.increment ();
    return ret;
  }

  /**
   * Remove the failed mail at the given index.
   *
   * @param sID
   *        The ID of the failed mail data to be removed.
   * @return <code>null</code> if no such data exists
   */
  @Nullable
  public FailedMailData remove (@Nullable final String sID)
  {
    if (StringHelper.isEmpty (sID))
      return null;

    return m_aRWLock.writeLockedGet (() -> internalRemove (sID));
  }

  @Nonnegative
  @MustBeLocked (ELockType.READ)
  protected int internalSize ()
  {
    return m_aMap.size ();
  }

  @Nonnegative
  public int size ()
  {
    return m_aRWLock.readLockedInt (this::internalSize);
  }

  @Nullable
  @MustBeLocked (ELockType.READ)
  protected FailedMailData internalGetFailedMailOfID (@Nullable final String sID)
  {
    return m_aMap.get (sID);
  }

  @Nullable
  public FailedMailData getFailedMailOfID (@Nullable final String sID)
  {
    return m_aRWLock.readLockedGet (() -> internalGetFailedMailOfID (sID));
  }

  @Nonnegative
  @MustBeLocked (ELockType.READ)
  protected int internalGetFailedMailCount ()
  {
    return m_aMap.size ();
  }

  @Nonnegative
  public int getFailedMailCount ()
  {
    return m_aRWLock.readLockedInt (this::internalGetFailedMailCount);
  }

  @NonNull
  @ReturnsMutableCopy
  @MustBeLocked (ELockType.READ)
  protected ICommonsList <FailedMailData> internalGetAllFailedMails ()
  {
    return m_aMap.copyOfValues ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <FailedMailData> getAllFailedMails ()
  {
    return m_aRWLock.readLockedGet (this::internalGetAllFailedMails);
  }

  @NonNull
  @ReturnsMutableCopy
  @MustBeLocked (ELockType.WRITE)
  protected ICommonsList <FailedMailData> internalRemoveAll ()
  {
    final ICommonsList <FailedMailData> aTempList = new CommonsArrayList <> (m_aMap.size ());
    if (!m_aMap.isEmpty ())
    {
      aTempList.addAll (m_aMap.values ());
      m_aMap.clear ();
    }
    return aTempList;
  }

  /**
   * Remove and return all failed mails.
   *
   * @return All currently available failed mails. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <FailedMailData> removeAll ()
  {
    return m_aRWLock.writeLockedGet (this::internalRemoveAll);
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("Map", m_aMap).getToString ();
  }
}
