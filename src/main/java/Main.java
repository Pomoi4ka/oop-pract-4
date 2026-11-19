import okhttp3.OkHttpClient;
import com.pengrad.telegrambot.*;
import com.pengrad.telegrambot.model.Update;
import java.util.List;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;

public class Main {
    TelegramBot bot;

    private Main() {
        String token = System.getenv("TOKEN");
        if (token == null) {
            System.err.println("error: TOKEN env var is not set");
            System.exit(1);
        }

        OkHttpClient.Builder builder = new OkHttpClient.Builder();

        String socksProxy = System.getenv("SOCKS_PROXY");
        if (socksProxy != null) {
            URI u = URI.create("socks5://" + socksProxy);
            int port = u.getPort() == -1 ? 1080 : u.getPort();
            Proxy proxy = new Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved(u.getHost(), port));
            builder = builder.proxy(proxy);
        }

        bot = new TelegramBot.Builder(token).okHttpClient(builder.build()).build();
    }

    private void standardErrorHandler(TelegramException e) {
        if (e.response() != null) {
            // got bad response from telegram
            e.response().errorCode();
            e.response().description();
        } else {
            // probably network error
            e.printStackTrace();
        }
    }

    private int processUpdates(List<Update> updates) {
        for (Update upd : updates) {
            System.out.println(upd);
        }

        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void run() {
        bot.setUpdatesListener(this::processUpdates, this::standardErrorHandler);
    }

    public static void main(String[] args) {
        new Main().run();
    }
}
