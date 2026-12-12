import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 本地联机 UDP 转发工具。
 *
 * <pre>
 *   NetEase 客户端（本地联机）  &lt;--UDP--&gt;  本工具  &lt;--UDP--&gt;  127.0.0.1:25565 (Geyser)
 * </pre>
 *
 * 只需原样转发 RakNet 数据报：每个客户端地址对应一个独立的出站 socket，
 * 服务端回包再按会话转回对应客户端。不修改任何字节。
 *
 * 用法：
 *   java UdpRelay.java [监听端口] [目标地址] [目标端口] [会话空闲秒数]
 * 默认：19132  127.0.0.1  25565  120
 *
 * 例：
 *   java UdpRelay.java 19132 127.0.0.1 25565
 */
public final class UdpRelay {

    private static final int BUFFER = 4096;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private final DatagramSocket listener;
    private final String targetHost;
    private final int targetPort;
    private final long idleMillis;
    private final Map<SocketAddress, Session> sessions = new ConcurrentHashMap<>();

    private UdpRelay(int listenPort, String targetHost, int targetPort, int idleSeconds) throws IOException {
        this.listener = new DatagramSocket(listenPort);
        this.targetHost = targetHost;
        this.targetPort = targetPort;
        this.idleMillis = idleSeconds * 1000L;
    }

    public static void main(String[] args) throws Exception {
        int listenPort = args.length > 0 ? Integer.parseInt(args[0]) : 19132;
        String host = args.length > 1 ? args[1] : "127.0.0.1";
        int port = args.length > 2 ? Integer.parseInt(args[2]) : 25565;
        int idle = args.length > 3 ? Integer.parseInt(args[3]) : 120;

        UdpRelay relay = new UdpRelay(listenPort, host, port, idle);
        log("监听 UDP " + listenPort + "  ->  " + host + ":" + port + "   会话空闲 " + idle + "s");
        relay.run();
    }

    private void run() {
        Thread sweeper = new Thread(this::sweepLoop, "relay-sweeper");
        sweeper.setDaemon(true);
        sweeper.start();

        byte[] buf = new byte[BUFFER];
        while (true) {
            DatagramPacket packet = new DatagramPacket(buf, buf.length);
            try {
                listener.receive(packet);
            } catch (IOException e) {
                log("接收失败: " + e.getMessage());
                continue;
            }
            SocketAddress client = packet.getSocketAddress();
            Session session = sessions.get(client);
            if (session == null || session.isClosed()) {
                session = openSession(client);
                if (session == null) continue;
            }
            session.touch();
            session.sendUpstream(packet.getData(), packet.getLength());
        }
    }

    private Session openSession(SocketAddress client) {
        try {
            DatagramSocket upstream = new DatagramSocket();
            upstream.connect(new InetSocketAddress(targetHost, targetPort));
            Session session = new Session(client, upstream);
            sessions.put(client, session);
            session.start();
            log("新会话 " + client + " -> " + targetHost + ":" + targetPort);
            return session;
        } catch (IOException e) {
            log("创建出站 socket 失败: " + e.getMessage());
            return null;
        }
    }

    private void sweepLoop() {
        while (true) {
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException ignored) {
                return;
            }
            long now = System.currentTimeMillis();
            for (Map.Entry<SocketAddress, Session> e : sessions.entrySet()) {
                Session s = e.getValue();
                if (s.isClosed() || now - s.lastActive > idleMillis) {
                    sessions.remove(e.getKey());
                    s.close();
                    log("会话结束 " + e.getKey());
                }
            }
        }
    }

    private final class Session implements Runnable {
        final SocketAddress client;
        final DatagramSocket upstream;
        volatile long lastActive = System.currentTimeMillis();
        volatile boolean closed;

        Session(SocketAddress client, DatagramSocket upstream) {
            this.client = client;
            this.upstream = upstream;
        }

        void start() {
            Thread t = new Thread(this, "relay-" + client);
            t.setDaemon(true);
            t.start();
        }

        void touch() {
            lastActive = System.currentTimeMillis();
        }

        boolean isClosed() {
            return closed || upstream.isClosed();
        }

        void sendUpstream(byte[] data, int len) {
            try {
                upstream.send(new DatagramPacket(data, len));
            } catch (IOException e) {
                log("上行转发失败: " + e.getMessage());
                close();
            }
        }

        @Override
        public void run() {
            byte[] buf = new byte[BUFFER];
            while (!closed) {
                DatagramPacket packet = new DatagramPacket(buf, buf.length);
                try {
                    upstream.receive(packet);
                } catch (IOException e) {
                    if (!closed) log("下行转发失败: " + e.getMessage());
                    break;
                }
                touch();
                try {
                    listener.send(new DatagramPacket(packet.getData(), packet.getLength(), client));
                } catch (IOException e) {
                    log("回写客户端失败: " + e.getMessage());
                    break;
                }
            }
            close();
        }

        void close() {
            if (closed) return;
            closed = true;
            upstream.close();
        }
    }

    private static void log(String text) {
        System.out.println(LocalTime.now().format(TIME) + " " + text);
    }
}
