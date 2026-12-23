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
package com.helger.servlet.mock;

import java.io.File;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.Enumeration;
import java.util.EventListener;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.OverrideOnDemand;
import com.helger.annotation.style.UnsupportedOperation;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.system.SystemProperties;
import com.helger.collection.base.EmptyEnumeration;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.collection.enumeration.EnumerationHelper;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resourceprovider.DefaultResourceProvider;
import com.helger.io.resourceprovider.IReadableResourceProvider;
import com.helger.servlet.ServletContextPathHolder;
import com.helger.servlet.SafeHttpServletRequest;
import com.helger.servlet.spec.IServletContext310To400Migration;
import com.helger.xml.util.mime.MimeTypeInfoManager;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterRegistration;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.Servlet;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRegistration;
import jakarta.servlet.ServletRegistration.Dynamic;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.SessionTrackingMode;
import jakarta.servlet.descriptor.JspConfigDescriptor;
import jakarta.servlet.http.HttpServletRequest;

/**
 * Mock implementation of the {@link ServletContext} interface.
 *
 * @author Philip Helger
 */
@ThreadSafe
public class MockServletContext implements IServletContext310To400Migration
{
  public static final int SERVLET_SPEC_MAJOR_VERSION = 5;
  public static final int SERVLET_SPEC_MINOR_VERSION = 0;
  public static final String DEFAULT_SERVLET_CONTEXT_NAME = "MockServletContext";
  public static final String DEFAULT_SERVLET_CONTEXT_PATH = "";
  private static final Logger LOGGER = LoggerFactory.getLogger (MockServletContext.class);
  private static final AtomicBoolean RE_THROW_LISTENER_EXCEPTION = new AtomicBoolean (false);

  private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
  private final IReadableResourceProvider m_aResourceProvider;
  private final String m_sResourceBasePath;
  @GuardedBy ("m_aRWLock")
  private String m_sContextPath;
  @GuardedBy ("m_aRWLock")
  private final ICommonsMap <String, ServletContext> m_aContexts = new CommonsHashMap <> ();
  @GuardedBy ("m_aRWLock")
  private final ICommonsOrderedMap <String, String> m_aInitParameters = new CommonsLinkedHashMap <> ();
  @GuardedBy ("m_aRWLock")
  private final ICommonsMap <String, Object> m_aAttributes = new CommonsHashMap <> ();
  @GuardedBy ("m_aRWLock")
  private String m_sServletContextName = DEFAULT_SERVLET_CONTEXT_NAME;
  private final MockServletPool m_aServletPool;
  @GuardedBy ("m_aRWLock")
  private boolean m_bInvalidated = false;

  /**
   * @return <code>true</code> if runtime exceptions from context listeners should be propagated to
   *         the outside or if they should be logged and processing should continue. Default is
   *         <code>false</code>.
   */
  public static boolean isReThrowListenerException ()
  {
    return RE_THROW_LISTENER_EXCEPTION.get ();
  }

  /**
   * @param bReThrowListenerException
   *        <code>true</code> to re-throw listener exceptions (on context inited and destroyed)
   */
  public static void setReThrowListenerException (final boolean bReThrowListenerException)
  {
    RE_THROW_LISTENER_EXCEPTION.set (bReThrowListenerException);
  }

  /**
   * Create a new MockServletContext.
   *
   * @param sContextPath
   *        The context path to use
   * @param sResourceBasePath
   *        the WAR root directory (should not end with a slash)
   * @param aResourceLoader
   *        the IReadableResourceProvider to use (or null for the default)
   * @param aInitParams
   *        Optional map with initialization parameters
   */
  protected MockServletContext (@Nullable final String sContextPath,
                                @Nullable final String sResourceBasePath,
                                @Nullable final IReadableResourceProvider aResourceLoader,
                                @Nullable final Map <String, String> aInitParams)
  {
    setContextPath (sContextPath);
    m_aResourceProvider = aResourceLoader != null ? aResourceLoader : new DefaultResourceProvider ();
    m_sResourceBasePath = sResourceBasePath != null ? sResourceBasePath : "";

    // Use JVM temp dir as ServletContext temp dir.
    final String sTempDir = SystemProperties.getTmpDir ();
    if (sTempDir != null)
      setAttribute ("tempdir", new File (sTempDir));

    if (aInitParams != null)
      for (final Map.Entry <String, String> aEntry : aInitParams.entrySet ())
        addInitParameter (aEntry.getKey (), aEntry.getValue ());

    m_aServletPool = new MockServletPool (this);
  }

  @OverrideOnDemand
  protected void initListeners ()
  {
    // Invoke all event listeners after the servlet context object itself
    // finished!
    final ServletContextEvent aSCE = new ServletContextEvent (this);
    for (final ServletContextListener aListener : MockHttpListener.getAllServletContextListeners ())
      try
      {
        aListener.contextInitialized (aSCE);
      }
      catch (final RuntimeException ex)
      {
        if (isReThrowListenerException ())
          throw ex;
        LOGGER.error ("Failed to call contextInitialized on " + aListener, ex);
      }
  }

  /**
   * Build a full resource location for the given path, prepending the resource base path of this
   * MockServletContext.
   *
   * @param sPath
   *        the path as specified
   * @return the full resource path
   */
  @NonNull
  protected String getResourceLocation (@NonNull final String sPath)
  {
    return m_aRWLock.readLockedGet (() -> StringHelper.startsWith (sPath, '/') ? m_sResourceBasePath + sPath
                                                                               : m_sResourceBasePath + "/" + sPath);
  }

  public final void setContextPath (@Nullable final String sContextPath)
  {
    m_aRWLock.writeLocked (() -> {
      if (StringHelper.isEmpty (sContextPath))
        m_sContextPath = "";
      else
        if (StringHelper.startsWith (sContextPath, '/'))
          m_sContextPath = sContextPath;
        else
          m_sContextPath = '/' + sContextPath;
      ServletContextPathHolder.setServletContextPath (m_sContextPath);
    });
  }

  /* This is a Servlet API 2.5 method. */
  @NonNull
  public String getContextPath ()
  {
    return m_aRWLock.readLockedGet (() -> m_sContextPath);
  }

  public void registerContext (@NonNull final String sContextPath, @NonNull final ServletContext aContext)
  {
    ValueEnforcer.notNull (sContextPath, "ContextPath");
    ValueEnforcer.notNull (aContext, "Context");
    m_aRWLock.writeLocked (() -> m_aContexts.put (sContextPath, aContext));
  }

  @Nullable
  public ServletContext getContext (@Nullable final String sContextPath)
  {
    return m_aRWLock.readLockedGet (() -> {
      if (m_sContextPath.equals (sContextPath))
        return this;
      return m_aContexts.get (sContextPath);
    });
  }

  @Nonnegative
  public int getMajorVersion ()
  {
    return SERVLET_SPEC_MAJOR_VERSION;
  }

  @Nonnegative
  public int getMinorVersion ()
  {
    return SERVLET_SPEC_MINOR_VERSION;
  }

  @Nullable
  public String getMimeType (@NonNull final String sFilename)
  {
    return MimeTypeInfoManager.getDefaultInstance ().getPrimaryMimeTypeStringForFilename (sFilename);
  }

  @UnsupportedOperation
  @Deprecated (forRemoval = false)
  @Nullable
  public ICommonsSet <String> getResourcePaths (final String sPath)
  {
    throw new UnsupportedOperationException ();
  }

  @Nullable
  public URL getResource (@NonNull final String sPath) throws MalformedURLException
  {
    final String sLocation = getResourceLocation (sPath);
    final IReadableResource aResource = m_aRWLock.readLockedGet (() -> m_aResourceProvider.getReadableResource (sLocation));
    if (!aResource.exists ())
      return null;
    return aResource.getAsURL ();
  }

  @Nullable
  public InputStream getResourceAsStream (@NonNull final String sPath)
  {
    final String sLocation = getResourceLocation (sPath);
    final IReadableResource aResource = m_aRWLock.readLockedGet (() -> m_aResourceProvider.getReadableResource (sLocation));
    if (!aResource.exists ())
      return null;
    return aResource.getInputStream ();
  }

  @NonNull
  public RequestDispatcher getRequestDispatcher (@NonNull final String sPath)
  {
    if (!StringHelper.startsWith (sPath, '/'))
      throw new IllegalArgumentException ("RequestDispatcher path at ServletContext level must start with '/'");
    return new MockRequestDispatcher (sPath);
  }

  @Nullable
  @Deprecated (forRemoval = false)
  public RequestDispatcher getNamedDispatcher (@Nullable final String sPath)
  {
    return null;
  }

  @Deprecated (forRemoval = false)
  @NonNull
  public Enumeration <Servlet> getServlets ()
  {
    return new EmptyEnumeration <> ();
  }

  @Deprecated (forRemoval = false)
  @NonNull
  public Enumeration <String> getServletNames ()
  {
    return new EmptyEnumeration <> ();
  }

  public void log (@Nullable final String sMessage)
  {
    LOGGER.info (sMessage);
  }

  @Deprecated (forRemoval = false)
  public void log (@Nullable final Exception ex, @Nullable final String sMessage)
  {
    LOGGER.info (sMessage, ex);
  }

  public void log (@Nullable final String sMessage, @Nullable final Throwable ex)
  {
    LOGGER.info (sMessage, ex);
  }

  @NonNull
  public String getRealPath (@NonNull final String sPath)
  {
    final String sLocation = getResourceLocation (sPath);
    final IReadableResource aResource = m_aRWLock.readLockedGet (() -> m_aResourceProvider.getReadableResource (sLocation));
    if (aResource == null)
      throw new IllegalStateException ("Failed to get real path of '" + sPath + "'");
    final File aFile = aResource.getAsFile ();
    if (aFile == null)
      throw new IllegalStateException ("Failed to convert resource " + aResource + " to a file");
    return aFile.getAbsolutePath ();
  }

  @NonNull
  @Nonempty
  public String getServerInfo ()
  {
    return "MockServletContext";
  }

  @Nullable
  public String getInitParameter (@NonNull final String sName)
  {
    ValueEnforcer.notNull (sName, "Name");
    return m_aRWLock.readLockedGet (() -> m_aInitParameters.get (sName));
  }

  public final void addInitParameter (@NonNull final String sName, @NonNull final String sValue)
  {
    ValueEnforcer.notNull (sName, "Name");
    ValueEnforcer.notNull (sValue, "Value");
    m_aRWLock.writeLocked (() -> m_aInitParameters.put (sName, sValue));
  }

  @NonNull
  public Enumeration <String> getInitParameterNames ()
  {
    return m_aRWLock.readLockedGet (() -> EnumerationHelper.getEnumeration (m_aInitParameters.keySet ()));
  }

  @Nullable
  public Object getAttribute (@NonNull final String sName)
  {
    ValueEnforcer.notNull (sName, "Name");
    return m_aRWLock.readLockedGet (() -> m_aAttributes.get (sName));
  }

  @NonNull
  public Enumeration <String> getAttributeNames ()
  {
    return EnumerationHelper.getEnumeration (m_aRWLock.readLockedGet (() -> m_aAttributes.keySet ()));
  }

  public final void setAttribute (@NonNull final String sName, @Nullable final Object aValue)
  {
    ValueEnforcer.notNull (sName, "Name");
    m_aRWLock.writeLocked (() -> {
      if (aValue != null)
        m_aAttributes.put (sName, aValue);
      else
        m_aAttributes.remove (sName);
    });
  }

  public void removeAttribute (@NonNull final String sName)
  {
    ValueEnforcer.notNull (sName, "Name");
    m_aRWLock.writeLocked (() -> m_aAttributes.remove (sName));
  }

  public void setServletContextName (@Nullable final String sServletContextName)
  {
    m_aRWLock.writeLocked (() -> m_sServletContextName = sServletContextName);
  }

  @Nullable
  public String getServletContextName ()
  {
    return m_aRWLock.readLockedGet (() -> m_sServletContextName);
  }

  /**
   * Create a new {@link MockServletConfig} object without servlet init parameters.
   *
   * @param sServletName
   *        Name of the servlet. May neither be <code>null</code> nor empty.
   * @return A new {@link MockServletConfig} object for this servlet context.
   */
  @NonNull
  public MockServletConfig createServletConfig (@NonNull @Nonempty final String sServletName)
  {
    return createServletConfig (sServletName, null);
  }

  /**
   * Create a new {@link MockServletConfig} object.
   *
   * @param sServletName
   *        Name of the servlet. May neither be <code>null</code> nor empty.
   * @param aServletInitParams
   *        The map with all servlet init parameters. May be <code>null</code> or empty.
   * @return A new {@link MockServletConfig} object for this servlet context.
   */
  @NonNull
  public MockServletConfig createServletConfig (@NonNull @Nonempty final String sServletName,
                                                @Nullable final Map <String, String> aServletInitParams)
  {
    return new MockServletConfig (this, sServletName, aServletInitParams);
  }

  /**
   * @return The servlet pool for registering mock servlets.
   */
  @NonNull
  public MockServletPool getServletPool ()
  {
    return m_aRWLock.readLockedGet (() -> m_aServletPool);
  }

  @Nullable
  public MockHttpServletResponse invoke (@NonNull final HttpServletRequest aHttpRequest)
  {
    ValueEnforcer.notNull (aHttpRequest, "HttpRequest");

    final SafeHttpServletRequest aSafeHttpRequest = SafeHttpServletRequest.wrap (aHttpRequest);

    // Find matching servlet
    final String sServletPath = aSafeHttpRequest.getServletPath ();
    final Servlet aServlet = m_aServletPool.getServletOfPath (sServletPath);
    if (aServlet == null)
    {
      LOGGER.error ("Found no servlet matching '" + sServletPath + "'");
      return null;
    }
    // Main invocation
    final MockHttpServletResponse ret = new MockHttpServletResponse ();
    try
    {
      aServlet.service (aHttpRequest, ret);
    }
    catch (final Exception ex)
    {
      throw new IllegalStateException ("Failed to invoke servlet " + aServlet + " for request " + aHttpRequest, ex);
    }
    return ret;
  }

  public void invalidate ()
  {
    m_aRWLock.writeLocked (() -> {
      if (m_bInvalidated)
        throw new IllegalStateException ("Servlet context already invalidated!");
      m_bInvalidated = true;

      // Destroy all servlets
      m_aServletPool.invalidate ();

      // Call all HTTP listener
      final ServletContextEvent aSCE = new ServletContextEvent (this);
      for (final ServletContextListener aListener : MockHttpListener.getAllServletContextListeners ())
        try
        {
          aListener.contextDestroyed (aSCE);
        }
        catch (final RuntimeException ex)
        {
          if (isReThrowListenerException ())
            throw ex;
          LOGGER.error ("Failed to call contextDestroyed on " + aListener, ex);
        }

      m_aAttributes.clear ();
    });
  }

  // Servlet 3.0 API

  public int getEffectiveMajorVersion ()
  {
    return SERVLET_SPEC_MAJOR_VERSION;
  }

  public int getEffectiveMinorVersion ()
  {
    return SERVLET_SPEC_MINOR_VERSION;
  }

  public boolean setInitParameter (final String sName, final String sValue)
  {
    addInitParameter (sName, sValue);
    return true;
  }

  @UnsupportedOperation
  @Nullable
  public Dynamic addServlet (final String servletName, final String className)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @Nullable
  public Dynamic addServlet (final String servletName, final Servlet servlet)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @Nullable
  public Dynamic addServlet (final String servletName, final Class <? extends Servlet> servletClass)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public <T extends Servlet> T createServlet (final Class <T> clazz) throws ServletException
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @Nullable
  public ServletRegistration getServletRegistration (final String servletName)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public ICommonsMap <String, ? extends ServletRegistration> getServletRegistrations ()
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public FilterRegistration.@Nullable Dynamic addFilter (final String filterName, final String className)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public FilterRegistration.@Nullable Dynamic addFilter (final String filterName, final Filter filter)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public FilterRegistration.@Nullable Dynamic addFilter (final String filterName, final Class <? extends Filter> filterClass)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public <T extends Filter> T createFilter (final Class <T> clazz) throws ServletException
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @Nullable
  public FilterRegistration getFilterRegistration (final String filterName)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public ICommonsMap <String, ? extends FilterRegistration> getFilterRegistrations ()
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public SessionCookieConfig getSessionCookieConfig ()
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public void setSessionTrackingModes (final Set <SessionTrackingMode> sessionTrackingModes)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public ICommonsSet <SessionTrackingMode> getDefaultSessionTrackingModes ()
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public ICommonsSet <SessionTrackingMode> getEffectiveSessionTrackingModes ()
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public void addListener (final String className)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public <T extends EventListener> void addListener (final T t)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  public void addListener (final Class <? extends EventListener> listenerClass)
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @NonNull
  public <T extends EventListener> T createListener (final Class <T> clazz) throws ServletException
  {
    throw new UnsupportedOperationException ();
  }

  @UnsupportedOperation
  @Nullable
  public JspConfigDescriptor getJspConfigDescriptor ()
  {
    throw new UnsupportedOperationException ();
  }

  @Nullable
  public ClassLoader getClassLoader ()
  {
    return getClass ().getClassLoader ();
  }

  @UnsupportedOperation
  public void declareRoles (final String... roleNames)
  {
    throw new UnsupportedOperationException ();
  }

  @Override
  @NonNull
  public String getVirtualServerName ()
  {
    return "Mock Server";
  }

  /**
   * Create a new {@link MockServletContext}, using no base path and no context path. The
   * initialization listeners are triggered automatically.
   *
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create ()
  {
    return create (null, "", null, null);
  }

  /**
   * Create a new {@link MockServletContext}, using no base path and no context path using the
   * provided initialization parameters. The initialization listeners are triggered automatically.
   *
   * @param aInitParams
   *        The init parameter. May be <code>null</code>.
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create (@Nullable final Map <String, String> aInitParams)
  {
    return create (null, "", null, aInitParams);
  }

  /**
   * Create a new {@link MockServletContext} using no base path but the provided context path. The
   * initialization listeners are triggered automatically.
   *
   * @param sContextPath
   *        The context path to use. May be <code>null</code>.
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create (@Nullable final String sContextPath)
  {
    return create (sContextPath, "", null, null);
  }

  /**
   * Create a new {@link MockServletContext} using the provided context path and init parameters.
   * The initialization listeners are triggered automatically.
   *
   * @param sContextPath
   *        Context path to use. May be <code>null</code>.
   * @param aInitParams
   *        The init parameter. May be <code>null</code>.
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create (@Nullable final String sContextPath,
                                           @Nullable final Map <String, String> aInitParams)
  {
    return create (sContextPath, "", null, aInitParams);
  }

  /**
   * Create a new {@link MockServletContext} using the provided context path and resource base oath.
   * The initialization listeners are triggered automatically.
   *
   * @param sContextPath
   *        The context path to use. May be <code>null</code>.
   * @param sResourceBasePath
   *        the WAR root directory (should not end with a slash). May be <code>null</code>.
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create (@Nullable final String sContextPath,
                                           @Nullable final String sResourceBasePath)
  {
    return create (sContextPath, sResourceBasePath, null, null);
  }

  /**
   * Create a new {@link MockServletContext} with all possible parameters.
   *
   * @param sContextPath
   *        The context path to use. May be <code>null</code>.
   * @param sResourceBasePath
   *        the WAR root directory (should not end with a slash). May be <code>null</code>.
   * @param aResourceLoader
   *        the IReadableResourceProvider to use. May be <code>null</code>.
   * @param aInitParams
   *        Optional map with initialization parameters. May be <code>null</code>.
   * @return The created {@link MockServletContext}
   */
  @NonNull
  public static MockServletContext create (@Nullable final String sContextPath,
                                           @Nullable final String sResourceBasePath,
                                           @Nullable final IReadableResourceProvider aResourceLoader,
                                           @Nullable final Map <String, String> aInitParams)
  {
    final MockServletContext ret = new MockServletContext (sContextPath,
                                                           sResourceBasePath,
                                                           aResourceLoader,
                                                           aInitParams);
    ret.initListeners ();
    return ret;
  }
}
