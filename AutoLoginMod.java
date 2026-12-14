package dox.autologin;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ConnectScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

public class AutoLoginMod implements ClientModInitializer {

    private static final String SERVER = "Play.lalamc.fun";
    private static final String PASSWORD = "WinnerDox7@pro";
    private static final int LOGIN_DELAY = 40;      // 2 seconds after joining
    private static final int RECONNECT_DELAY = 100; // 5 seconds after a kick
    private static final int JOIN_TIMEOUT = 120;    // 6 seconds to join, else retry

    private boolean started = false;
    private int loginTicks = -1;
    private int reconnectTicks = -1;
    private int attemptTicks = -1;
    private int retryTicks = -1;

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            loginTicks = LOGIN_DELAY;
            reconnectTicks = -1;
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> loginTicks = -1);
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        // Send /login after joining
        if (loginTicks >= 0 && client.player != null && client.getNetworkHandler() != null) {
            if (--loginTicks < 0) {
                client.getNetworkHandler().sendChatCommand("login " + PASSWORD);
            }
        }

        // 6-second watchdog: if not joined, leave the connecting screen and retry
        if (attemptTicks >= 0) {
            if (client.world != null) {
                attemptTicks = -1;
            } else if (++attemptTicks >= JOIN_TIMEOUT) {
                attemptTicks = -1;
                if (client.currentScreen instanceof ConnectScreen) {
                    client.setScreen(new TitleScreen());
                }
                retryTicks = 20;
            }
        }
        if (retryTicks >= 0 && --retryTicks < 0 && client.world == null) {
            connect(client);
            return;
        }

        // First connect on game launch
        if (!started && client.currentScreen instanceof TitleScreen) {
            started = true;
            connect(client);
            return;
        }

        // Reconnect after kick / failed connection
        if (started && client.world == null && client.currentScreen instanceof DisconnectedScreen) {
            if (reconnectTicks < 0) reconnectTicks = RECONNECT_DELAY;
            if (--reconnectTicks < 0) {
                reconnectTicks = -1;
                connect(client);
            }
        }
    }

    private void connect(MinecraftClient client) {
        attemptTicks = 0;
        ServerAddress addr = ServerAddress.parse(SERVER);
        ServerInfo info = new ServerInfo("AutoLogin", SERVER, ServerInfo.ServerType.OTHER);
        ConnectScreen.connect(new TitleScreen(), client, addr, info, false, null);
    }
}
