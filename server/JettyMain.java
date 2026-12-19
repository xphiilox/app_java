import java.io.File;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.webapp.WebAppContext;

/** One web application, no demo applications, management endpoints or AJP. */
public final class JettyMain {
    public static void main(String[] args) throws Exception {
        Server server = new Server(8080);
        server.setSendServerVersion(false);
        server.setStopAtShutdown(true);
        WebAppContext app = new WebAppContext();
        app.setContextPath("/");
        app.setWar(new File(args[0]).getCanonicalPath());
        app.setCopyWebDir(false);
        app.setThrowUnavailableOnStartupException(true);
        server.setHandler(app);
        server.start();
        System.out.println("[YZR] Jetty " + Server.getVersion() + " started");

        // The development compiler signals only after it has installed a complete build.
        if (args.length == 2) {
            File reload = new File(args[1]);
            while (server.isRunning()) {
                Thread.sleep(500);
                if (reload.delete()) {
                    app.stop();
                    app.start();
                    System.out.println("[YZR] Jetty web application reloaded");
                }
            }
        }
        server.join();
    }
}
