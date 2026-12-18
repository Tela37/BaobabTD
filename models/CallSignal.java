package td.teladoum.baobab.models;

public class CallSignal {
    private int callerId;
    private String callerName;
    private String callerAvatar;
    private boolean isVideoCall;
    private long timestamp;
    private String type; // "offer", "answer", "ice", "end"
    private String sdp;
    private String iceCandidate;
    private int iceSdpMLineIndex;
    private String iceSdpMid;

    public CallSignal() {}

    public CallSignal(int callerId, String callerName, String callerAvatar, boolean isVideoCall, long timestamp) {
        this.callerId = callerId;
        this.callerName = callerName;
        this.callerAvatar = callerAvatar;
        this.isVideoCall = isVideoCall;
        this.timestamp = timestamp;
    }

    public int getCallerId() { return callerId; }
    public void setCallerId(int callerId) { this.callerId = callerId; }

    public String getCallerName() { return callerName; }
    public void setCallerName(String callerName) { this.callerName = callerName; }

    public String getCallerAvatar() { return callerAvatar; }
    public void setCallerAvatar(String callerAvatar) { this.callerAvatar = callerAvatar; }

    public boolean isVideoCall() { return isVideoCall; }
    public void setVideoCall(boolean videoCall) { isVideoCall = videoCall; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getSdp() { return sdp; }
    public void setSdp(String sdp) { this.sdp = sdp; }

    public String getIceCandidate() { return iceCandidate; }
    public void setIceCandidate(String iceCandidate) { this.iceCandidate = iceCandidate; }

    public int getIceSdpMLineIndex() { return iceSdpMLineIndex; }
    public void setIceSdpMLineIndex(int iceSdpMLineIndex) { this.iceSdpMLineIndex = iceSdpMLineIndex; }

    public String getIceSdpMid() { return iceSdpMid; }
    public void setIceSdpMid(String iceSdpMid) { this.iceSdpMid = iceSdpMid; }
}
