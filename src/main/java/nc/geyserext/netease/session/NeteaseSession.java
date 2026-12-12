/*
 * Copyright (c) 2026 EiluDick/ZDarkZ
 * Released under the MIT License.
 */

package nc.geyserext.netease.session;

import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodecHelper;
import org.geysermc.geyser.session.GeyserSession;

public class NeteaseSession {

    private final GeyserSession session;
    private final BedrockCodec codec;
    private final BedrockCodecHelper helper;
    private final int protocolVersion;
    private boolean loginDeferred;
    private boolean authenticated;
    private long uid;

    public NeteaseSession(GeyserSession session, int protocolVersion, BedrockCodec codec) {
        this.session = session;
        this.protocolVersion = protocolVersion;
        this.codec = codec;
        this.helper = codec.createHelper();
        this.uid = Math.abs(System.nanoTime());
    }

    public GeyserSession session() { return session; }
    public int protocolVersion() { return protocolVersion; }
    public BedrockCodec codec() { return codec; }
    public BedrockCodecHelper helper() { return helper; }
    public boolean loginDeferred() { return loginDeferred; }
    public void setLoginDeferred(boolean v) { loginDeferred = v; }
    public boolean authenticated() { return authenticated; }
    public void setAuthenticated(boolean v) { authenticated = v; }
    public long uid() { return uid; }
    public void setUid(long v) { uid = v; }
}
