package app.noam.extension.chesscom.burnin;

import android.view.MotionEvent;
import android.view.Window;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** Sees where a window is touched, and passes everything on unchanged. */
final class TouchWatcher implements InvocationHandler {
    interface Listener {
        void down(float rawX, float rawY);
    }

    private final Window.Callback original;
    private final Listener listener;

    private TouchWatcher(Window.Callback original, Listener listener) {
        this.original = original;
        this.listener = listener;
    }

    static void watch(Window window, Listener listener) {
        Window.Callback callback = window == null ? null : window.getCallback();
        if (callback == null) return;
        if (Proxy.isProxyClass(callback.getClass()) && Proxy.getInvocationHandler(callback) instanceof TouchWatcher) {
            return;
        }
        window.setCallback((Window.Callback) Proxy.newProxyInstance(TouchWatcher.class.getClassLoader(),
            new Class<?>[]{Window.Callback.class}, new TouchWatcher(callback, listener)));
    }

    @Override
    public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
        if ("dispatchTouchEvent".equals(method.getName()) && args != null && args[0] instanceof MotionEvent) {
            MotionEvent event = (MotionEvent) args[0];
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) listener.down(event.getRawX(), event.getRawY());
        }
        if (method.getDeclaringClass() == Object.class) {
            if ("equals".equals(method.getName())) return proxy == args[0];
            if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
        }
        try {
            return method.invoke(original, args);
        } catch (InvocationTargetException exception) {
            throw exception.getCause();
        }
    }
}
