# Flash client protocol
How the Flash world client talks to the server. This is Narya's Presents protocol (serialized Java
objects over TCP) with Whirled's own services on top.

Every service, method id and class layout is listed in [FLASH_REFERENCE.md](FLASH_REFERENCE.md).

* [Connections](#connections)
* [Encoding](#encoding)
* [Messages](#messages)
* [Logging on](#logging-on)
* [Distributed objects](#distributed-objects)
* [Calling services](#calling-services)
* [Staying connected](#staying-connected)
* [Rooms](#rooms)
* [Chat](#chat)
* [Games](#games)
* [Parties](#parties)
* [Known mismatches](#known-mismatches)
* [Source](#source)

A session in short:

```
client                                server
AuthRequest                   ->
                              <-      AuthResponse               code "success"
                              <-      BootstrapNotification      clientOid, services
SubscribeRequest clientOid    ->
                              <-      ObjectResponse             MemberClientObject, bodyOid
SubscribeRequest bodyOid      ->
                              <-      ObjectResponse             MemberObject
ForwardEventRequest           ->                                 MsoySceneService.moveTo(scene)
                              <-      EventNotification          moveSucceeded(placeOid, ...)
SubscribeRequest placeOid     ->
                              <-      ObjectResponse             RoomObject
LogoffRequest                 ->
                                      closes the connection
```

# Connections
Plain TCP, not encrypted. The Java client library also knows encrypted requests and UDP datagrams; the
Flash client uses neither.

| Port | Setting | Use |
| --- | --- | --- |
| 47624 | `server_ports` | the protocol described here |
| 47623 or 843 | `socket_policy_port` | Flash socket policy |
| 47626 | `ws_proxy_port` | the same protocol over WebSocket, for Ruffle |

A client can have up to three connections at once: one to the world server, one to a
[game](#games) server and one to a [party](#parties) server. They speak the same protocol, each with its
own credentials, objects and class codes.

## Finding the server
The client is given `host` and `port` as flashvars. An embedded client without them asks over HTTP, with
paths relative to `server_url`:

| Request | Response |
| --- | --- |
| `GET embed/` | `host:port\n` |
| `GET embed/s<sceneId>` | the same. If another server has the scene, `moveTo` says so, see [Rooms](#rooms) |
| `GET embed/g<gameId>` | `gameHost:gamePort:groupHost:groupPort\n` |

## Socket policy
Flash Player wants a policy file before it opens a socket. It connects to the policy port, and the server
writes the policy without waiting for the request. Clients that aren't Flash Player can skip this.

## WebSocket
Browsers can't open TCP sockets, so Ruffle goes through a proxy on the server:

```
ws://<host>:47626/ws/<host>/<port>        from http pages
wss://<page host>/ws/<host>/<port>        from https pages, through the front web server
```

The path names the server and port to connect to. Only our own hosts, on their game and policy ports,
are allowed; for others the socket is closed with code 1008.

Binary frames carry the bytes of the TCP stream. Where one frame ends and the next begins means nothing:
a message can be split over frames, and a frame can hold several messages. Text frames are ignored.

# Encoding
All numbers are big-endian.

## Frames
```cpp
struct
{
    int32_t length; // including these four bytes
    char[length - 4] message; // exactly one object
};
```

## Objects
Everything is a serialized Java object. An object starts with a code for its class:

```cpp
struct
{
    int16_t code;
    if(code < 0){ // first use of a class, its code is -code from now on
        uint16_t classNameLength;
        char[classNameLength] className;
    }
    if(code != 0) // 0 is null
        char[] body; // depends on the class
};
```

* Codes count up from 1 in the order in which classes are first sent.
* Each direction has its own codes, and they last as long as the connection.
* The name is that of the Java class, such as `com.threerings.msoy.item.data.all.Item$UsedAs`, also for
  classes that have a different name in ActionScript.
* An object doesn't have a length. A reader that doesn't know a class can't skip it, and has lost the rest
  of the frame.

The body is the fields of the class, one after another without names or padding. Fields of the superclass
come first, then those of the class itself in the order in which they're declared. Static, `transient` and
`@NotStreamable` fields are skipped.

## Fields
How a field is encoded depends on its *declared* type:

| Type | Encoding |
| --- | --- |
| `boolean`, `byte` | 1 byte |
| `short`, `char` | 2 bytes |
| `int`, `float` | 4 bytes |
| `long`, `double` | 8 bytes |
| `java.util.Date` | 8 bytes, milliseconds since 1970 |
| `String`, `Integer` and other boxed types, `int[]` and other primitive arrays, `Object[]`, `List`, `Set`, `Map` | a boolean, then if it's true the bare value without a class code |
| anything else, including enums, `Object`, `String[]` and `DSet` | an object with its class code |

In the class layouts of this document `?` marks the kind with a boolean and `*` the kind with a class code.

## Values
The body of the types that aren't plain classes:

| Class | Body |
| --- | --- |
| `java.lang.String` | `uint16` length in bytes, then modified UTF-8 |
| `java.lang.Integer` etc. | the same as the primitive |
| `[I`, `[B` and other primitive arrays | `int32` count, then the values |
| `[Ljava.lang.Object;` | `int32` count, then objects |
| `java.util.List`, `java.util.Set` | `int32` count, then objects |
| `java.util.Map` | `int32` count, then a key object and a value object for each |
| arrays of a class that isn't final, `[Lcom.example.Foo;` | `int32` count, then objects |
| arrays of a final class: `[Ljava.lang.String;`, boxed types, enums, arrays of arrays such as `[[B` | see below |
| enums | the byte from [the reference](FLASH_REFERENCE.md#enums) |

Arrays of a final class don't have codes for their elements. Which of them are null is in a mask instead:

```cpp
struct
{
    int32_t count;
    uint16_t maskLength; // (count + 7) / 8
    uint8_t[maskLength] mask; // bit (i % 8) of byte (i / 8) is set if element i isn't null
    Element[] elements; // the bare values of those that aren't null
};
```

Modified UTF-8 is that of Java's `DataOutput`: characters outside the BMP, such as most emoji, are two
surrogates of three bytes each. The server can't read a four byte sequence, and closes the connection.

ActionScript only has `int` and `Number`, so what the Flash client sends as an `Object` is an `Integer`
or a `Double`, unless it's wrapped explicitly.

## Classes with their own format
| Class | Body |
| --- | --- |
| `com.threerings.presents.dobj.DSet` | `int32` count, then objects |
| `com.threerings.util.StreamableArrayList` | `int32` count, then objects |
| `com.threerings.util.StreamableHashMap` | `int32` count, then a key object and a value object for each |
| `com.threerings.util.StreamableHashIntMap`, `com.whirled.game.data.GameMap` | `int32` count, then an `int32` key and a value object for each |
| `com.threerings.presents.dobj.OidList` | `int[]? oids`, `int32` size. Ids after the first `size` are padding |
| every `*Marshaller` of a service | `int32 invOid`, `int32 invCode`, see [Calling services](#calling-services) |
| every `*Marshaller` of a listener | `int16 requestId`, see [Responses](#responses) |

## Properties
Objects that hold the properties of a game or of a room entity have those after their last field:

```cpp
struct
{
    int32_t count;
    struct
    {
        uint16_t nameLength;
        char[nameLength] name; // regular UTF-8
        Object* value;
    }[count] properties;
};
```

These are `AVRGameObject`, `ParlorGameObject`, `PlayerObject`, `RoomPropertiesObject` and
`WhirledGameObject`.

Values that come from user code (properties, memories, arguments of sprite messages) are opaque to the
server. They are a `byte[]` of AMF3, except that

* a `Dictionary` is the byte 99, then an AMF3 array of alternating keys and values
* a property that holds an array is sent as `[[B`, with each element encoded separately
* a property that holds a dictionary is sent as a `GameMap`, with each value encoded separately

An encoded memory can't be larger than 4096 bytes.

# Messages
The classes that a frame can have in it, all in `com.threerings.presents.net`. They start with
`int16 messageId`, left out here. The client counts up from 1 and wraps at 32767. The server sends -1.

## From the client
```
AuthRequest                Credentials* creds, String? version, String? timeZone, String[]* bootGroups
SubscribeRequest           int oid
UnsubscribeRequest         int oid
ForwardEventRequest        DEvent* event
PingRequest
ThrottleUpdatedMessage     int messagesPerSec
LogoffRequest
CompoundUpstreamMessage    List<UpstreamMessage>? messages
```

## From the server
```
AuthResponse               AuthResponseData* data
BootstrapNotification      BootstrapData* data
ObjectResponse             DObject* object
FailureResponse            int oid, String? message
UnsubscribeResponse        int oid
EventNotification          DEvent* event
PongResponse               long serverTime, int processDelay
UpdateThrottleMessage      int messagesPerSec
CompoundDownstreamMessage  List<DownstreamMessage>? messages
```

# Logging on
The client starts with an `AuthRequest`. `version` has to be exactly the server's
`DeploymentConfig.version`, which is `0` in development builds. `timeZone` looks like `GMT+01:00`.

`bootGroups` are the groups of services that the client wants to use. The world client asks for `presents`,
`crowd`, `whirled`, `msoy`, `msoy.world` and `msoy.game`.

## Credentials
```
com.threerings.msoy.data.MsoyCredentials (abstract)
    String? sessionToken
    String? visitorId
    int affiliateId
    String? vector
    int themeId
    Name* username

com.threerings.msoy.data.WorldCredentials : MsoyCredentials
    String? ident
    boolean featuredPlaceView
    String? password              // MD5 as hex

com.threerings.msoy.game.data.GameCredentials : MsoyCredentials

com.threerings.msoy.party.data.PartyCredentials : MsoyCredentials
    int partyId
```

The world server uses the first of these that applies:

1. `sessionToken`: the session of a member or guest, the same token as on the web site.
2. `username` and `password`: `username` is the e-mail address. A guest that has an account but didn't
   register has an empty password. If that account was purged, the next ones apply.
3. `featuredPlaceView`: an anonymous viewer with member id 0 and without an avatar.
4. Otherwise the server **creates a guest account**. Use `featuredPlaceView` when testing, unless you want
   one for each connection.

## Response
```
com.threerings.msoy.data.MsoyAuthResponseData
    int oid                       // always 0
    String? code
    String? sessionToken          // to use from now on, null if we logged on with one
    String? ident
    String? warning
```

`code` is `success`, or what went wrong:

| Code | |
| --- | --- |
| `m.version_mismatch` | our version is older, followed by the server's version |
| `m.newer_version` | our version is newer, comparing the two as strings |
| `m.invalid_logon` | wrong name or password |
| `m.session_expired` | the token isn't valid anymore |
| `m.too_many_logons` | too many failed attempts |
| `m.banned`, `m.temp_banned` | followed by the reason, and by the time that is left |
| `m.server_closed`, `m.server_error`, `m.access_denied` | |

The server leaves the connection open when it refuses a logon. The client has to close it.

Codes like these, here and everywhere else that the server sends an error, are translation keys that can
have arguments: `key|argument|argument`. An argument that starts with `~` is literal text, others are keys
themselves. `\!` stands for a `|` and `\\` for a `\`. A key can name the bundle that it's in, as in
`%general:m.key`.

## Bootstrap
After a success the server sends a `BootstrapNotification` with

```
com.threerings.msoy.data.MsoyBootstrapData
    int connectionId
    int clientOid
    List<InvocationMarshaller>? services
    int[]? mutedMemberIds         // world server only
```

`services` has an object for each service in the requested groups. Go by its class to find out which one it
is. The ids in it are different each time that the server is started.

Then the client

1. subscribes to `clientOid`. Responses and notifications arrive on this object, so do it before calling a
   service.
2. registers its [receivers](#notifications).
3. waits until `bodyOid` of that `MemberClientObject` isn't 0. When the server is full the client is in a
   queue, and `position` is its place in it.
4. subscribes to `bodyOid`, the `MemberObject`: name, avatar, friends, coins, and the like.
5. calls `MsoyService.dispatchDeferredNotifications`, to get what was held back until now.

## Example
A featured place viewer with a version that the server doesn't have, asking for the group `presents`:

```
00 00 00 b2                                         length, 178
ff ff  00 27 "com.threerings.presents.net.AuthRequest"    class 1
00 01                                               messageId
ff fe  00 29 "com.threerings.msoy.data.WorldCredentials"  class 2
00                                                  sessionToken, null
00                                                  visitorId, null
00 00 00 00                                         affiliateId
00                                                  vector, null
00 00 00 00                                         themeId
00 00                                               username, null
00                                                  ident, null
01                                                  featuredPlaceView
00                                                  password, null
01  00 0d "not-a-version"                           version
01  00 09 "GMT+00:00"                               timeZone
ff fd  00 13 "[Ljava.lang.String;"                  class 3
00 00 00 01                                         count
00 01  01                                           mask, one byte
00 08 "presents"
```

The response:

```
00 00 00 7c                                         length, 124
ff ff  00 28 "com.threerings.presents.net.AuthResponse"   class 1
ff ff                                               messageId, -1
ff fe  00 2d "com.threerings.msoy.data.MsoyAuthResponseData"  class 2
00 00 00 00                                         oid
01  00 0f "m.newer_version"                         code
00  00  00                                          sessionToken, ident, warning, null
```

# Distributed objects
The server's state is in distributed objects, each with an id (oid). A client subscribes to an object with
`SubscribeRequest`, and gets either an `ObjectResponse` with all of it or a `FailureResponse`. From then on
it gets an `EventNotification` for every change, until it sends an `UnsubscribeRequest`. The server
confirms that with an `UnsubscribeResponse`; events can still arrive before it.

Failure messages are `m.no_such_object\t<oid>` and `m.access_denied\t<oid>`. The user objects of others are
always denied.

## Events
In `com.threerings.presents.dobj`. All start with `int targetOid`, and the ones marked with + then have
`String? name`, the name of the field or message.

```
AttributeChangedEvent +          Object* value
ElementUpdatedEvent +            Object* value, int index
EntryAddedEvent +                DSet.Entry* entry
EntryUpdatedEvent +              DSet.Entry* entry
EntryRemovedEvent +              Comparable* key
ObjectAddedEvent +               int oid           // to an OidList
ObjectRemovedEvent +             int oid
MessageEvent +                   Object[]? args
ServerMessageEvent +             Object[]? args
ObjectDestroyedEvent
CompoundEvent                    StreamableArrayList<DEvent>* events
InvocationRequestEvent           int invCode, byte methodId, Object[]? args
InvocationResponseEvent          short requestId, byte methodId, Object[]? args
InvocationNotificationEvent      short receiverId, byte methodId, Object[]? args
```

Events of a `CompoundEvent` are to be applied together. Two more are Whirled's own:

```
com.threerings.msoy.room.data.MemoryChangedEvent +    ItemIdent* entity, String? key, byte[]? value
com.whirled.game.data.PropertySetEvent +              Object* data, Integer? key, boolean isArray
```

## Events from the client
The client doesn't change objects itself, but calls a service that does. It can send, in a
`ForwardEventRequest`:

* `InvocationRequestEvent`
* `MessageEvent`, on objects that allow it
* changes to `receivers` of its own client object

Others are dropped. The server logs that, but doesn't tell the client.

# Calling services
A service in the bootstrap data, or in a field of an object, is a `*Marshaller` with an `invOid` and an
`invCode`. To call a method, send an `InvocationRequestEvent` with

* `targetOid`: the `invOid`
* `invCode`: the `invCode`
* `methodId`: from [the reference](FLASH_REFERENCE.md#services)
* `args`: the arguments, each as an object. An `int` is a `java.lang.Integer`, and so on.

Method ids are the position in an alphabetical list of the methods. They change when a method is added,
which is why the version has to match.

## Responses
Methods that respond have a listener as an argument. It's an object of the class in
[the reference](FLASH_REFERENCE.md#listeners), usually one of

```
com.threerings.presents.data.InvocationMarshaller$ListenerMarshaller
com.threerings.presents.data.InvocationMarshaller$ConfirmMarshaller
com.threerings.presents.data.InvocationMarshaller$ResultMarshaller
```

and its body is an `int16` that the client picks, the `requestId`. The Flash client counts up from 0.

The response is an `InvocationResponseEvent` on the client object, with the same `requestId`:

| Method | Arguments | |
| --- | --- | --- |
| 0 | `String` reason | it failed, any listener can get this |
| 1 | none | `ConfirmListener`: it succeeded |
| 1 | the result | `ResultListener`: it succeeded |

Other listeners have methods of their own. A `ListenerMarshaller` only hears about failures. There may be
no response at all: the Flash client forgets about a request after 90 seconds.

## Notifications
The server can also call the client. For each receiver in
[the reference](FLASH_REFERENCE.md#receivers) that the client has, it picks a `receiverId` and adds an entry
to `receivers` of its client object:

```
com.threerings.presents.client.InvocationReceiver$Registration
    String? receiverCode
    short receiverId
```

The Flash client first sets `receivers` to an empty `DSet` with an `AttributeChangedEvent`, then sends an
`EntryAddedEvent` for each. Calls are an `InvocationNotificationEvent` with that `receiverId`.

# Staying connected
* The Flash client sends a `PingRequest` when it hasn't sent anything for 60 seconds. The server drops the
  connection after 90 seconds of silence.
* A client can send 110 messages in 10 seconds before it's disconnected. The Flash client keeps itself to
  10 a second. A compound message counts as one.
* When the server sends an `UpdateThrottleMessage`, the client changes its rate and answers with a
  `ThrottleUpdatedMessage` with the same number.
* `PongResponse` is also used to find the difference with the server's clock. The Flash client sends three
  pings every 10 minutes, and uses the median. For each,
  `latency = (received - sent - processDelay) / 2`.
* To leave, send a `LogoffRequest`. The server closes the connection.
* The world session ends with its connection. Logging on again with the same account ends the older
  session. A party session waits 10 seconds for the client to come back.

# Rooms
A room is a scene: a `MsoySceneModel` with its furniture, which clients can cache by version, and a
`RoomObject` with who and what is in it now.

To enter one, call `MsoySceneService.moveTo(sceneId, version, portalId, destLoc, listener)`. `version` is
that of the cached model or 0, `portalId` is that of the door that we came through or -1, and `destLoc` can be
null. The listener is a `MsoySceneMarshaller$MsoySceneMoveMarshaller`:

| Method | | What to do |
| --- | --- | --- |
| 1 | `moveRequiresServerSwitch(host, ports)` | log off, log on there, and call `moveTo` again |
| 2 | `moveSucceeded(placeOid, config)` | the cached model is current |
| 3 | `moveSucceededWithScene(placeOid, config, model)` | use this model |
| 4 | `moveSucceededWithUpdates(placeOid, config, updates)` | apply these to the cached model |
| 5 | `moveToBeHandledByAVRG(gameId, sceneId)` | the game that we're playing does the move |
| 6 | `selectGift(avatars, groupName)` | pick an avatar, call `WorldService.acceptAndProceed`, and call `moveTo` again |

Then subscribe to `placeOid`, the `RoomObject`:

* `occupantInfo` has everyone in the room, and `occupantLocs` where they are. To walk, call
  `SpotService.changeLocation`.
* `memories` has the memories of furniture, avatars and pets. They change with a `MemoryChangedEvent`.
* `controllers` has which client runs the code of an entity.
* `roomService` has everything else to do in a room: editing it, controlling entities, sending sprite
  messages, the playlist. Changes to the room
  itself are broadcast as the `MessageEvent` `scene_update`, with a `SceneUpdate`.
* Messages of sprites are the `MessageEvent`s `sprMsg` and `sprSig`.

The server can move the client by itself, with `forcedMove(sceneId)` of the `SceneReceiver`. The client
then calls `moveTo` as usual.

# Chat
All of it arrives as `MessageEvent`s:

| To | Send with | Arrives as |
| --- | --- | --- |
| a room or game | `speakService.speak` of the place object | `crowd.chat` on the place object |
| one member | `ChatService.tell` | `crowd.chat` on their `MemberObject` |
| a channel | `ChannelSpeakService.speak` | `crowd.chat.channel` on the `MemberObject` |

`crowd.chat` has a `ChatMessage`, `crowd.chat.channel` a `MsoyChatChannel` and then a message.

| `mode` | |
| --- | --- |
| 0 | speak |
| 1 | think |
| 2 | emote |
| 3 | shout |
| 4 | broadcast |

| `MsoyChatChannel.type` | |
| --- | --- |
| 1 | member |
| 2 | group |
| 3 | private, not implemented by the server |
| 4 | room |
| 5 | Jabber |

# Games
Games are on their own servers. `WorldGameService.locateGame(gameId)` on the world connection responds with
the host and port. The client opens a second connection there with `GameCredentials`, using the
`sessionToken` of the world session. The client object of that connection is the `PlayerObject` itself, there
isn't a separate `bodyOid`.

**Lobbied games**: `LobbyService.identifyLobby` responds with the oid of a `LobbyObject`. Its
`tableService` is used to create and join tables. When a table is ready the `ParlorReceiver` gets
`gameIsReady(gameOid)`, and the client enters the game with `LocationService.moveTo(gameOid)`.

**AVRGs**, the games that are played in rooms: `AVRService.activateGame` responds with
`avrgJoined(placeOid, config)`. The world connection stays in the room meanwhile.

# Parties
`PartyBoardService.locateParty` and `createParty` on the world connection respond with
`foundParty(partyId, host, port)`. The client opens another connection there with `PartyCredentials`: the
`sessionToken` and the `partyId`. The bootstrap data is a `PartyBootstrapData`, with `int partyOid` after
the `services`. Subscribe to that for the `PartyObject`, and use its `partyService`.

# Known mismatches
Where the Flash client reads something else than what the server sends:

* `Item.ratingSum` is an `int`, but the Flash client reads it as the `float` `rating`. The rest is read
  correctly, as both are 4 bytes, but `rating` is nonsense.
* `ItemListInfo` has an `int memberId` after `listId` that the Flash client doesn't read. It would lose
  the rest of the frame, but doesn't use the class at the moment.

# Source
| | Server | Flash client |
| --- | --- | --- |
| Encoding | [Streamer.java](../projects/narya/core/src/main/java/com/threerings/io/Streamer.java) | [ObjectInputStream.as](../projects/narya/aslib/src/main/as/com/threerings/io/ObjectInputStream.as), [ObjectOutputStream.as](../projects/narya/aslib/src/main/as/com/threerings/io/ObjectOutputStream.as) |
| Connection | [PresentsSession.java](../projects/narya/core/src/main/java/com/threerings/presents/server/PresentsSession.java) | [Communicator.as](../projects/narya/aslib/src/main/as/com/threerings/presents/client/Communicator.as), [Client.as](../projects/narya/aslib/src/main/as/com/threerings/presents/client/Client.as) |
| Services | [InvocationManager.java](../projects/narya/core/src/main/java/com/threerings/presents/server/InvocationManager.java) | [InvocationDirector.as](../projects/narya/aslib/src/main/as/com/threerings/presents/client/InvocationDirector.as) |
| Logging on | [MsoyAuthenticator.java](../src/java/com/threerings/msoy/server/MsoyAuthenticator.java) | [MsoyClient.as](../src/as/com/threerings/msoy/client/MsoyClient.as), [WorldClient.as](../src/as/com/threerings/msoy/world/client/WorldClient.as) |
| Policy | [MsoyPolicyServer.java](../src/java/com/threerings/msoy/server/MsoyPolicyServer.java) | |
| WebSocket | [MsoyWebSocketProxy.java](../src/java/com/threerings/msoy/server/MsoyWebSocketProxy.java) | [RuffleSupport.java](../src/gwt/client/util/RuffleSupport.java) |
| Finding the server | [EmbedRouterServlet.java](../src/java/com/threerings/msoy/web/server/EmbedRouterServlet.java) | [DeploymentConfig.as.tmpl](../src/as/com/threerings/msoy/client/DeploymentConfig.as.tmpl) |
