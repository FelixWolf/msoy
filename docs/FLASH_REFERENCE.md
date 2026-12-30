# Flash client protocol reference
The services, listeners and classes that the world client exchanges with the server. See
[FLASH.md](FLASH.md) for how these are encoded and used.

These lists were generated on 2026-12-30 from the compiled Java classes, using the same field order as
Narya's `Streamer`. They go stale when a service, distributed object or streamable class changes. Method
ids in particular are assigned alphabetically by `ant genservice`, so adding a method renumbers the ones
after it. When in doubt, the generated `*Marshaller` classes and the field order in the Java class are
right and this file is wrong.

Classes that only thane, the bureau launcher or other servers use are left out.

* [Services](#services)
* [Listeners](#listeners)
* [Receivers](#receivers)
* [Messages](#messages)
* [Classes](#classes)
* [Enums](#enums)

# Services
The number is the method id. The last argument is often a listener, see [Listeners](#listeners). What a
`ResultListener` gets as its result is described in the comments of the matching `*Service` interface.

## Group `presents`
Always requested.

### `com.threerings.presents.data.TimeBaseMarshaller`
```
 1  getTimeOid(String timeBase, GotTimeBaseListener listener)
```

## Group `crowd`
### `com.threerings.crowd.chat.data.ChatMarshaller`
```
 1  away(String message)
 2  broadcast(String message, InvocationListener listener)
 3  tell(Name target, String message, TellListener listener)
```

### `com.threerings.crowd.data.BodyMarshaller`
```
 1  setIdle(boolean idle)
```

### `com.threerings.crowd.data.LocationMarshaller`
```
 1  leavePlace()
 2  moveTo(int placeId, MoveListener listener)
```

### `com.threerings.crowd.chat.data.ChannelSpeakMarshaller`
```
 1  speak(ChatChannel channel, String message, byte mode)
```

## Group `whirled`
Rooms are entered with `MsoySceneMarshaller.moveTo`, not with `SceneMarshaller.moveTo` or `SpotMarshaller.traversePortal`.

### `com.threerings.whirled.data.SceneMarshaller`
```
 1  moveTo(int sceneId, int sceneVer, SceneMoveListener listener)
```

### `com.threerings.whirled.spot.data.SpotMarshaller`
```
 1  changeLocation(int sceneId, Location loc, ConfirmListener listener)
 2  clusterSpeak(String message, byte mode)
 3  joinCluster(int friendOid, ConfirmListener listener)
 4  traversePortal(int sceneId, int portalId, int destSceneVer, SpotSceneMoveListener listener)
```

### `com.threerings.msoy.room.data.MsoySceneMarshaller`
```
 1  moveTo(int sceneId, int version, int portalId, MsoyLocation destLoc, MsoySceneMoveListener listener)
```

## Group `msoy`
### `com.threerings.msoy.data.MemberMarshaller`
```
 1  acknowledgeWarning()
 2  bootFromPlace(int booteeId, ConfirmListener listener)
 3  complainMember(int memberId, String complaint)
 4  getCurrentMemberLocation(int memberId, ResultListener listener)
 5  getDisplayName(int memberId, ResultListener listener)
 6  inviteAllToBeFriends(int[] memberIds, ConfirmListener listener)
 7  inviteToBeFriend(int friendId, ResultListener listener)
 8  setAway(String message, ConfirmListener listener)
 9  setDisplayName(String name, ConfirmListener listener)
10  setMuted(int muteeId, boolean muted, ConfirmListener listener)
11  updateStatus(String status, InvocationListener listener)
```

### `com.threerings.msoy.data.MsoyMarshaller`
```
 1  dispatchDeferredNotifications()
 2  emailShare(boolean isGame, String placeName, int placeId, String[] emails, String message, boolean friend, ConfirmListener listener)
 3  getABTestGroup(String testName, boolean logEvent, ResultListener listener)
 4  purchaseAndSendBroadcast(int authedCost, String message, ResultListener listener)
 5  secureBroadcastQuote(ResultListener listener)
 6  setHearingGroupChat(int groupId, boolean hear, ConfirmListener listener)
 7  trackTestAction(String test, String action)
```

## Group `msoy.world`
### `com.threerings.msoy.world.data.WorldMarshaller`
```
 1  acceptAndProceed(int giftCatalogId, ConfirmListener listener)
 2  completeDjTutorial(InvocationListener listener)
 3  ditchFollower(int memberId, InvocationListener listener)
 4  followMember(int memberId, InvocationListener listener)
 5  getHomeId(byte ownerType, int ownerId, HomeResultListener listener)
 6  getHomePageGridItems(ResultListener listener)
 7  inviteToFollow(int memberId, InvocationListener listener)
 8  setAvatar(int avatarId, ConfirmListener listener)
 9  setHomeSceneId(int ownerType, int ownerId, int sceneId, ConfirmListener listener)
```

### `com.threerings.msoy.item.data.ItemMarshaller`
```
 1  addFlag(ItemIdent item, ItemFlag.Kind kind, String comment, ConfirmListener listener)
 2  deleteItem(ItemIdent item, ConfirmListener listener)
 3  getCatalogId(ItemIdent item, ResultListener listener)
 4  getItemNames(ItemIdent[] item, ResultListener listener)
 5  getMatureItems(ItemIdent[] items, ResultListener listener)
 6  peepItem(ItemIdent item, ResultListener listener)
 7  reclaimItem(ItemIdent item, ConfirmListener listener)
```

### `com.threerings.msoy.avrg.data.AVRMarshaller`
```
 1  activateGame(int gameId, AVRGameJoinListener listener)
 2  deactivateGame(int gameId, ConfirmListener listener)
```

### `com.threerings.msoy.chat.data.JabberMarshaller`
```
 1  registerIM(String gateway, String username, String password, InvocationListener listener)
 2  sendMessage(JabberName name, String message, ResultListener listener)
 3  unregisterIM(String gateway, InvocationListener listener)
```

### `com.threerings.msoy.party.data.PartyBoardMarshaller`
```
 1  createParty(Currency currency, int authedCost, String name, int groupId, boolean inviteAllFriends, JoinListener jl)
 2  getCreateCost(ResultListener rl)
 3  getPartyBoard(byte mode, ResultListener rl)
 4  getPartyDetail(int partyId, ResultListener rl)
 5  locateParty(int partyId, JoinListener jl)
```

### `com.threerings.orth.room.data.PetMarshaller`
```
 1  callPet(int petId, ConfirmListener listener)
 2  orderPet(int petId, int order, ConfirmListener listener)
 3  sendChat(int bodyOid, int sceneId, String message, ConfirmListener listener)
```

### `com.threerings.msoy.world.tour.data.TourMarshaller`
```
 1  endTour()
 2  nextRoom(boolean finishedLoadingCurrentRoom, ResultListener listener)
```

## Group `msoy.game`
### `com.threerings.msoy.game.data.WorldGameMarshaller`
```
 1  getTablesWaiting(ResultListener listener)
 2  inviteFriends(int gameId, int[] friendIds)
 3  locateGame(int gameId, LocationListener listener)
```

### `com.threerings.msoy.game.data.LobbyMarshaller`
```
 1  identifyLobby(int gameId, ResultListener listener)
 2  playNow(int gameId, int playerId, ResultListener listener)
```

### `com.threerings.msoy.game.data.GameGameMarshaller`
```
 1  complainPlayer(int memberId, String complaint)
 2  getTrophies(int gameId, ResultListener listener)
 3  removeDevelopmentTrophies(int gameId, ConfirmListener listener)
```

## Group `parlor`
### `com.threerings.parlor.data.ParlorMarshaller`
```
 1  cancel(int inviteId, InvocationListener listener)
 2  invite(Name invitee, GameConfig config, InviteListener listener)
 3  respond(int inviteId, int code, Object arg, InvocationListener listener)
 4  startSolitaire(GameConfig config, ConfirmListener listener)
```

## Services found in objects
These are not in the bootstrap data. They are the value of a field of an object that the client has subscribed to.

### `com.threerings.crowd.chat.data.SpeakMarshaller`
In `PlaceObject.speakService`.
```
 1  speak(String message, byte mode)
```

### `com.threerings.msoy.room.data.RoomMarshaller`
In `RoomObject.roomService`.
```
 1  addOrRemoveSong(int audioId, boolean add, ConfirmListener listener)
 2  bootDj(int memberId, InvocationListener listener)
 3  changeLocation(ItemIdent item, Location newloc)
 4  despawnMob(int gameId, String mobId, InvocationListener listener)
 5  editRoom(ResultListener listener)
 6  jumpToSong(int audioId, ConfirmListener listener)
 7  moveMob(int gameId, String mobId, Location newLoc, InvocationListener listener)
 8  publishRoom(InvocationListener listener)
 9  quitDjing()
10  rateRoom(byte rating, InvocationListener listener)
11  rateTrack(int audioId, boolean like)
12  requestControl(ItemIdent item)
13  sendPostcard(String[] recips, String subject, String caption, String snapURL, ConfirmListener listener)
14  sendSpriteMessage(ItemIdent item, String name, byte[] arg, boolean isAction)
15  sendSpriteSignal(String name, byte[] arg)
16  setActorState(ItemIdent item, int actorOid, String state)
17  setTrackIndex(int audioId, int index)
18  songEnded(int playCount)
19  spawnMob(int gameId, String mobId, String mobName, Location startLoc, InvocationListener listener)
20  updateMemory(ItemIdent ident, String key, byte[] newValue, ResultListener listener)
21  updateRoom(SceneUpdate update, InvocationListener listener)
```

### `com.threerings.msoy.party.data.PartyMarshaller`
In `PartyObject.partyService`.
```
 1  assignLeader(int memberId, InvocationListener il)
 2  bootMember(int memberId, InvocationListener il)
 3  inviteMember(int memberId, InvocationListener il)
 4  moveParty(int sceneId, InvocationListener il)
 5  setGame(int gameId, byte gameState, int gameOid, InvocationListener il)
 6  updateDisband(boolean disband, InvocationListener il)
 7  updateRecruitment(byte recruitment, InvocationListener il)
 8  updateStatus(String status, InvocationListener il)
```

### `com.threerings.parlor.data.TableMarshaller`
In `LobbyObject.tableService`.
```
 1  bootPlayer(int tableId, Name target, InvocationListener listener)
 2  createTable(TableConfig tableConfig, GameConfig config, ResultListener listener)
 3  joinTable(int tableId, int position, InvocationListener listener)
 4  leaveTable(int tableId, InvocationListener listener)
 5  startTableNow(int tableId, InvocationListener listener)
```

### `com.threerings.msoy.avrg.data.AVRGameMarshaller`
In `AVRGameObject.avrgService`.
```
 1  completeTask(int playerId, String questId, float payoutLevel, ConfirmListener listener)
 2  loadOfflinePlayer(int playerId, ResultListener listener)
 3  movePlayerToRoom(int playerId, int roomId, MsoyLocation exit, InvocationListener listener)
 4  setIdle(boolean nowIdle, ConfirmListener listener)
 5  setOfflinePlayerProperty(int playerId, String propName, Object data, Integer key, boolean isArray, ConfirmListener listener)
```

### `com.whirled.game.data.WhirledGameMarshaller`
In `WhirledGameObject.whirledGameService`.
```
 1  addToCollection(String collName, byte[][] data, boolean clearExisting, InvocationListener listener)
 2  checkDictionaryWord(String locale, String dictionary, String word, ResultListener listener)
 3  endGameWithScores(int[] playerIds, int[] scores, int payoutType, int gameMode, InvocationListener listener)
 4  endGameWithWinners(int[] winners, int[] losers, int payoutType, InvocationListener listener)
 5  endRound(int nextRoundDelay, InvocationListener listener)
 6  endTurn(int nextPlayerId, InvocationListener listener)
 7  getCookie(int playerId, InvocationListener listener)
 8  getDictionaryLetterSet(String locale, String dictionary, int count, ResultListener listener)
 9  getDictionaryWords(String locale, String dictionary, int count, ResultListener listener)
10  getFromCollection(String collName, boolean consume, int count, String msgOrPropName, int playerId, ConfirmListener listener)
11  makePlayerAI(int playerId, InvocationListener listener)
12  mergeCollection(String srcColl, String intoColl, InvocationListener listener)
13  restartGameIn(int seconds, InvocationListener listener)
14  setCookie(byte[] cookie, int playerId, InvocationListener listener)
15  setTicker(String tickerName, int msOfDelay, InvocationListener listener)
```

### `com.whirled.game.data.PropertySpaceMarshaller`
In `propertyService` or `propertiesService` of game, player and room property objects.
```
 1  setProperty(String propName, Object data, Integer key, boolean isArray, boolean testAndSet, Object testValue, InvocationListener listener)
```

### `com.whirled.game.data.WhirledGameMessageMarshaller`
In `messageService` of game and room property objects.
```
 1  sendMessage(String msgName, Object value, InvocationListener listener)
 2  sendPrivateMessage(String msgName, Object value, int[] members, InvocationListener listener)
```

### `com.whirled.game.data.ContentMarshaller`
In `contentService` of game objects.
```
 1  consumeItemPack(int playerId, String ident, InvocationListener listener)
 2  purchaseItemPack(int playerId, String ident, InvocationListener listener)
```

### `com.whirled.game.data.PrizeMarshaller`
In `prizeService` of game objects.
```
 1  awardPrize(String ident, int playerId, InvocationListener listener)
 2  awardTrophy(String ident, int playerId, InvocationListener listener)
```

# Listeners
The class to send for each listener argument, and the methods that the server responds with. Every
listener can also get method 0, `requestFailed(String reason)`.

### `InvocationListener`
Class `com.threerings.presents.data.InvocationMarshaller$ListenerMarshaller`

### `ConfirmListener`
Class `com.threerings.presents.data.InvocationMarshaller$ConfirmMarshaller`
```
 1  requestProcessed()
```

### `ResultListener`
Class `com.threerings.presents.data.InvocationMarshaller$ResultMarshaller`
```
 1  requestProcessed(Object result)
```

### `TellListener`
Class `com.threerings.crowd.chat.data.ChatMarshaller$TellMarshaller`
```
 1  tellSucceeded(long idleTime, String awayMessage)
```

### `MoveListener`
Class `com.threerings.crowd.data.LocationMarshaller$MoveMarshaller`
```
 1  moveSucceeded(PlaceConfig config)
```

### `AVRGameJoinListener`
Class `com.threerings.msoy.avrg.data.AVRMarshaller$AVRGameJoinMarshaller`
```
 1  avrgJoined(int placeId, AVRGameConfig config)
```

### `LocationListener`
Class `com.threerings.msoy.game.data.WorldGameMarshaller$LocationMarshaller`
```
 1  gameLocated(String host, int port, boolean inWorld)
```

### `JoinListener`
Class `com.threerings.msoy.party.data.PartyBoardMarshaller$JoinMarshaller`
```
 1  foundParty(int partyId, String hostname, int port)
 2  priceUpdated(PriceQuote newQuote)
```

### `MsoySceneMoveListener`
Class `com.threerings.msoy.room.data.MsoySceneMarshaller$MsoySceneMoveMarshaller`
```
 1  moveRequiresServerSwitch(String hostname, int[] ports)
 2  moveSucceeded(int placeId, PlaceConfig config)
 3  moveSucceededWithScene(int placeId, PlaceConfig config, SceneModel model)
 4  moveSucceededWithUpdates(int placeId, PlaceConfig config, SceneUpdate[] updates)
 5  moveToBeHandledByAVRG(int gameId, int sceneId)
 6  selectGift(Avatar[] avatars, String groupName)
```

### `HomeResultListener`
Class `com.threerings.msoy.world.data.WorldMarshaller$HomeResultMarshaller`
```
 1  readyToEnter(int sceneId)
 2  selectGift(Avatar[] avatars, int sceneId)
```

### `InviteListener`
Class `com.threerings.parlor.data.ParlorMarshaller$InviteMarshaller`
```
 1  inviteReceived(int inviteId)
```

### `GotTimeBaseListener`
Class `com.threerings.presents.data.TimeBaseMarshaller$GotTimeBaseMarshaller`
```
 1  gotTimeOid(int timeOid)
```

### `SceneMoveListener`
Class `com.threerings.whirled.data.SceneMarshaller$SceneMoveMarshaller`
```
 1  moveRequiresServerSwitch(String hostname, int[] ports)
 2  moveSucceeded(int placeId, PlaceConfig config)
 3  moveSucceededWithScene(int placeId, PlaceConfig config, SceneModel model)
 4  moveSucceededWithUpdates(int placeId, PlaceConfig config, SceneUpdate[] updates)
```

### `SpotSceneMoveListener`
Class `com.threerings.whirled.spot.data.SpotMarshaller$SpotSceneMoveMarshaller`
```
 1  moveRequiresServerSwitch(String hostname, int[] ports)
 2  moveSucceeded(int placeId, PlaceConfig config)
 3  moveSucceededWithScene(int placeId, PlaceConfig config, SceneModel model)
 4  moveSucceededWithUpdates(int placeId, PlaceConfig config, SceneUpdate[] updates)
 5  requestCancelled()
```

# Receivers
The methods that the server can call on the client. See
[Notifications](FLASH.md#notifications) for how a receiver is registered.

### `LocationReceiver`
Receiver code `58f2830e027f4f3377e100ef12332497`
```
 1  forcedMove(int placeId)
```

### `SceneReceiver`
Receiver code `c4d0cf66b81a6e83d119b2d607725651`
```
 1  forcedMove(int sceneId)
```

### `ParlorReceiver`
Receiver code `5ef9ee0d359c42a9024498ee9aad119a`
```
 1  gameIsReady(int gameOid)
 2  receivedInvite(int remoteId, Name inviter, GameConfig config)
 3  receivedInviteCancellation(int remoteId)
 4  receivedInviteResponse(int remoteId, int code, Object arg)
```

# Messages
`MessageEvent`s that the server sends, by the object that they are sent on.

| Object | Name | Arguments |
| --- | --- | --- |
| any place, `MemberObject` | `crowd.chat` | `ChatMessage` |
| `MemberObject` | `crowd.chat.channel` | `MsoyChatChannel`, `UserMessage` |
| `MemberObject` | `notification` | a subclass of `Notification` |
| `MemberObject` | `folMov` | `Integer` scene id, whoever we follow went there |
| `RoomObject` | `sprMsg` | `ItemIdent` or null, `String` name, `byte[]` argument, `Boolean` is it an action |
| `RoomObject` | `sprSig` | `String` name, `byte[]` argument |
| `RoomObject` | `scene_update` | a subclass of `SceneUpdate` |
| `RoomObject` | `track_skipped` | |
| `PartyObject` | `notification` | a subclass of `Notification` |
| `PlayerObject` | `TrophyAwarded` | `Trophy` |
| `PlayerObject` | `PrizeAwarded` | `Item` |
| `PlayerObject` | `TaskCompleted` | `String` quest id, `Integer` payout, `Boolean` was it really awarded |
| game objects | `Umsg`, `Utick`, `Uchat` | messages, tickers and chat of the game itself |
| `PlayerObject` | `CoinsAwarded` | `Integer` coins, `Integer` percentile, `Boolean` was it really awarded, `Boolean` does the player have a cookie |

# Classes
Fields in the order in which they are sent, after those of the class behind the colon. A field is written
as `type name`, where the type is followed by

* nothing for a primitive that is always there
* `?` for a value that follows a boolean that tells whether it's there
* `*` for an object, which has its class code in front

as explained in [Fields](FLASH.md#fields). `*` can be any subclass of the type. `MediaDesc`,
`NavItemData` and `Location` are interfaces: look for `*MediaDesc`, `*NavItemData` and `MsoyLocation`.

## `com.threerings.crowd.chat.data`
```
abstract class ChatChannel

abstract class ChatMessage
    String? message
    String? bundle

class SystemMessage : ChatMessage
    byte attentionLevel

class TellFeedbackMessage : UserMessage
    boolean _failure

class UserMessage : ChatMessage
    Name* speaker
    byte mode

class UserSystemMessage : SystemMessage
    Name* speaker
```

## `com.threerings.crowd.data`
```
class BodyObject : ClientObject
    Place* location
    byte status
    String? awayMessage

class OccupantInfo
    Integer? bodyOid
    Name* username
    byte status

class Place
    int placeOid

abstract class PlaceConfig

class PlaceObject : DObject
    OidList* occupants
    DSet<OccupantInfo>* occupantInfo
    SpeakMarshaller* speakService

class TokenRing
    int _tokens
```

## `com.threerings.msoy.avrg.data`
```
class AVRGameConfig : PlaceConfig
    String? name
    String? description
    MediaDesc* thumbMedia
    MediaDesc* splashMedia
    int _gameId
    GameDefinition* _gameDef

class AVRGameObject : PlaceObject
    DSet<PlayerLocation>* playerLocs
    DSet<PartySummary>* parties
    DSet<PartyLeader>* partyLeaders
    GameData[]* gameData
    AVRGameMarshaller* avrgService
    ContentMarshaller* contentService
    PrizeMarshaller* prizeService
    WhirledGameMessageMarshaller* messageService
    PropertySpaceMarshaller* propertiesService
    boolean isApproved
    // followed by its properties, after the fields of any subclass

class AVRGameOccupantInfo : OccupantInfo
    int _partyId

class PlayerLocation
    int playerId
    int sceneId
```

## `com.threerings.msoy.badge.data.all`
```
abstract class Badge
    int badgeCode
    int level
    String? levelUnits
    int coinValue

class EarnedBadge : Badge
    Long? whenEarned

class InProgressBadge : Badge
    float progress
```

## `com.threerings.msoy.chat.data`
```
class MsoyChatChannel : ChatChannel
    int type
    Name* ident
```

## `com.threerings.msoy.comment.data.all`
```
class CommentType
    byte _type
```

## `com.threerings.msoy.data`
```
class AVRGameNavItemData : BasicNavItemData
    int _groupId

class BasicNavItemData
    int _id
    String? _name

class GwtPageNavItemData
    String? _name
    String? _page
    String? _args

class HomePageItem
    byte _action
    NavItemData* _navItemData
    MediaDesc* _image

class LurkerName : Name

class MemberClientObject : ClientObject
    int bodyOid
    int position

class MemberExperience
    Long? dateOccurred
    byte action
    int data

class MemberLocation
    int memberId
    int sceneId
    int gameId
    boolean avrGame

class MemberObject : BodyObject
    VizMemberName* memberName
    String? actorState
    int coins
    int bars
    int level
    MemberName* following
    DSet<MemberName>* followers
    MsoyTokenRing* tokens
    int homeSceneId
    GroupName* theme
    Avatar* avatar
    DSet<Avatar>* avatarCache
    DSet<FriendEntry>* friends
    DSet<GatewayEntry>* gateways
    DSet<ContactEntry>* imContacts
    DSet<GroupMembership>* groups
    int newMailCount
    GameSummary* game
    int walkingId
    String? headline
    VisitorInfo* visitorInfo
    boolean onTour
    int partyId
    DSet<MemberExperience>* experiences
    DSet<Track>* tracks
    boolean showMature

class MsoyTokenRing : TokenRing
```

## `com.threerings.msoy.data.all`
```
class ChannelName : Name
    int _creatorId

class CloudfrontMediaDesc : HashMediaDesc
    int _expiration
    String? _signature

class ContactEntry
    JabberName* name
    boolean online

class FriendEntry : PlayerEntry
    String? status

class GatewayEntry
    String? gateway
    boolean online
    String? username

class GroupName : Name
    int _groupId

class HashMediaDesc
    byte _mimeType
    byte _constraint
    byte[]? hash

class JabberName : Name
    String? _displayName

abstract class MediaDescImpl

class MemberName : OrthName

class PlayerEntry
    VizMemberName* name

class RoomName : Name
    int _sceneId

class StaticMediaDesc
    byte _mimeType
    byte _constraint
    String? _itemType
    String? _mediaType

class VisitorInfo
    String? id
    boolean isAuthoritative

class VizMemberName : MemberName
    MediaDesc* _photo
```

## `com.threerings.msoy.game.data`
```
class GameSummary
    int gameId
    String? name
    String? description
    boolean avrGame
    MediaDesc* thumbMedia
    int creatorId

class LobbyObject : DObject
    GameSummary* game
    GameDefinition* gameDef
    DSet<Table>* tables
    TableMarshaller* tableService
    int groupId
    MediaDesc* splashMedia

class MsoyGameDefinition : GameDefinition
    boolean lwjgl
    boolean isAgentMPOnly
    boolean roomless
    String? serverMedia
    String? bureauId
    int maxWidth
    int maxHeight

class MsoyMatchConfig : TableMatchConfig
    int type
    boolean unwatchable
    boolean autoSingle

class MsoyTableConfig : TableConfig
    String? title
    int partyId

class ParlorGameConfig : WhirledGameConfig
    GameSummary* game
    int groupId
    MediaDesc* splashMedia

class ParlorGameObject : WhirledGameObject
    String? name
    DSet<PartySummary>* parties
    DSet<PartyLeader>* partyLeaders
    // followed by its properties, after the fields of any subclass

class ParlorGameOccupantInfo : WhirledGameOccupantInfo
    int _partyId
    boolean _subscriber

class PlayerObject : WhirledPlayerObject
    VizMemberName* memberName
    MsoyTokenRing* tokens
    GameSummary* game
    int coins
    int bars
    VisitorInfo* visitorInfo
    PropertySpaceMarshaller* propertyService
    // followed by its properties, after the fields of any subclass

class TablesWaiting
    int gameId
    String? name
```

## `com.threerings.msoy.game.data.all`
```
class Trophy
    int gameId
    String? name
    String? ident
    String? description
    MediaDesc* trophyMedia
    Long? whenEarned
```

## `com.threerings.msoy.group.data.all`
```
class Group
    int groupId
    String? name
    String? blurb
    MediaDesc* logo
    int homeSceneId
    int creatorId
    long creationDate
    Group.Policy* policy
    Group.Perm* threadPerm
    Group.Perm* postPerm
    Group.Perm* partyPerm
    int memberCount
    int gameId
    boolean official

class GroupMembership
    GroupName* group
    GroupMembership.Rank* rank
```

## `com.threerings.msoy.item.data.all`
```
class Audio : Item
    MediaDesc* audioMedia

class Avatar : Item
    MediaDesc* avatarMedia
    float scale

class Decor : Item
    byte type
    short height
    short width
    short depth
    float horizon
    boolean hideWalls
    float actorScale
    float furniScale

class DefaultItemMediaDesc : StaticMediaDesc
    MsoyItemType* _itemType

class Document : Item
    MediaDesc* docMedia

class Furniture : Item
    String? action
    short hotSpotX
    short hotSpotY

abstract class GameItem : Item
    int gameId

abstract class IdentGameItem : GameItem
    String? ident

abstract class Item
    int itemId
    int sourceId
    byte attrs
    int creatorId
    int ownerId
    int catalogId
    int ratingSum
    int ratingCount
    Item.UsedAs* used
    int location
    double lastTouched
    String? name
    String? description
    boolean mature
    MediaDesc* _thumbMedia
    MediaDesc* _furniMedia

class ItemIdent
    MsoyItemType* type
    int itemId

class ItemPack : IdentGameItem

class Launcher : GameItem
    boolean isAVRG

class LevelPack : IdentGameItem
    boolean premium

class Pet : Item

class Photo : Item
    MediaDesc* photoMedia
    int photoWidth
    int photoHeight

class Prize : IdentGameItem
    MsoyItemType* targetType
    int targetCatalogId

class Prop : IdentGameItem
    int gameId

class Toy : Item

class TrophySource : IdentGameItem
    int sortOrder
    boolean secret

class Video : Item
    MediaDesc* videoMedia
```

## `com.threerings.msoy.money.data.all`
```
class PriceQuote
    Currency* _listedCurrency
    int _coins
    int _bars
    int _coinChange
    float _rate
    int _centsPerBar
```

## `com.threerings.msoy.notify.data`
```
class BadgeEarnedNotification
    EarnedBadge* _badge

class EntityCommentedNotification
    boolean _isRoom
    boolean _isProfile
    boolean _isGame
    CommentType* _entityType
    int _entityId
    String? _entityName

class FollowInviteNotification
    MemberName* _inviter

class GameInviteNotification
    MemberName* _inviter
    String? _game
    int _gameId

class InviteAcceptedNotification
    MemberName* _invitee
    String? _inviteeEmail

class LevelUpNotification
    int _newLevel

class MoneyNotification
    Currency* currency
    int delta
    String? _msg

class PartyInviteNotification
    MemberName* _inviter
    int _partyId
    String? _partyName

class PokeNotification
    MemberName* _poker
```

## `com.threerings.msoy.party.data`
```
class PartierObject : BodyObject
    VizMemberName* memberName
    int partyId

class PartyBoardInfo
    PartySummary* summary
    PartyInfo* info

class PartyDetail : PartyBoardInfo
    PartyPeep[]* peeps

class PartyInfo
    int id
    int leaderId
    String? status
    byte statusType
    int population
    byte recruitment

class PartyLeader
    int partyId
    int leaderId

class PartyObject : DObject
    int id
    String? name
    MediaDesc* icon
    GroupName* group
    DSet<PartyPeep>* peeps
    int leaderId
    int sceneId
    int gameId
    byte gameState
    int gameOid
    String? status
    byte statusType
    byte recruitment
    boolean disband
    PartyMarshaller* partyService

class PartyPeep : PlayerEntry
    int joinOrder

class PartySummary
    int id
    String? name
    GroupName* group
    MediaDesc* icon
```

## `com.threerings.msoy.room.data`
```
abstract class ActorInfo : OccupantInfo
    MediaDesc* _media
    ItemIdent* _ident
    String? _state
    byte _flags

abstract class Controllable

class ControllableEntity : Controllable
    ItemIdent* _ident

class Deejay
    int memberId
    long startedAt
    int lastRating

class EntityControl
    Controllable* controlled
    int controllerOid

class EntityMemories
    ItemIdent* ident
    StreamableHashMap<String, byte[]>* memories
    boolean modified

class FurniData
    short id
    MsoyItemType* itemType
    int itemId
    MediaDesc* media
    MsoyLocation* loc
    byte layoutInfo
    float scaleX
    float scaleY
    float rotation
    short hotSpotX
    short hotSpotY
    byte actionType
    String? actionData

abstract class FurniUpdate : SceneUpdate
    FurniData* data

class FurniUpdate$Add : FurniUpdate

class FurniUpdate$Change : FurniUpdate

class FurniUpdate$Remove : FurniUpdate

class MemberInfo : ActorInfo
    float _scale
    GameSummary* _game
    int _partyId

class MobInfo : OccupantInfo
    int _gameId
    String? _ident

class MsoyLocation
    float x
    float y
    float z
    short orient

class MsoyPortal : Portal
    MsoyLocation* dest

class MsoySceneModel : SceneModel
    byte accessControl
    byte playlistControl
    byte ownerType
    int ownerId
    Name* ownerName
    int themeId
    int gameId
    FurniData[]* furnis
    MsoyLocation* entrance
    Decor* decor
    int backgroundColor
    boolean noPuppet

class ObserverInfo : OccupantInfo

class PetInfo : ActorInfo

class PetName : Name
    int _petId
    int _ownerId

class PuppetName : MemberName

class RecentTrack : Track
    VizMemberName* dj
    int rating

class RoomConfig : PlaceConfig

class RoomObject : SpotSceneObject
    String? name
    Name* owner
    byte accessControl
    RoomMarshaller* roomService
    DSet<EntityMemories>* memories
    DSet<EntityControl>* controllers
    DSet<RoomPropertiesEntry>* propertySpaces
    DSet<PartySummary>* parties
    DSet<PartyLeader>* partyLeaders
    DSet<Audio>* playlist
    int currentSongId
    DSet<Deejay>* djs
    int currentDj
    Track* track
    int trackRating
    DSet<RecentTrack>* recentTracks
    int playCount

class RoomPropertiesEntry
    int ownerId
    int propsOid

class RoomPropertiesObject : DObject
    PropertySpaceMarshaller* propertiesService
    WhirledGameMessageMarshaller* messageService
    // followed by its properties, after the fields of any subclass

class SceneAttrsUpdate : SceneUpdate
    String? name
    byte accessControl
    byte playlistControl
    Decor* decor
    MsoyLocation* entrance
    int backgroundColor
    boolean noPuppet

class SceneOwnershipUpdate : SceneUpdate
    byte ownerType
    int ownerId
    Name* ownerName
    boolean lockToOwner

class Track
    Audio* audio
    int order
```

## `com.threerings.orth.data`
```
class OrthCredentials
    String? sessionToken
    Name* _username

class OrthName : Name
    int _id
```

## `com.threerings.parlor.data`
```
class ChoiceParameter : Parameter
    String[]* choices
    String? start

abstract class Parameter
    String? ident
    String? name
    String? tip

class RangeParameter : Parameter
    int minimum
    int maximum
    int start

class Table
    int tableId
    int lobbyOid
    int gameOid
    Name[]* players
    Name[]* watchers
    GameConfig* config
    TableConfig* tconfig

class TableConfig
    int desiredPlayerCount
    int minimumPlayerCount
    int[][]* teamMemberIndices
    boolean privateTable

class ToggleParameter : Parameter
    boolean start
```

## `com.threerings.parlor.game.data`
```
class GameAI
    int personality
    int skill

abstract class GameConfig : PlaceConfig
    Name[]* players
    boolean rated
    GameAI[]* ais

class GameObject : PlaceObject
    int state
    boolean isRated
    boolean isPrivate
    Name[]* players
    boolean[]? winners
    int sessionId
    int[]? playerStatus
```

## `com.threerings.presents.client`
```
class InvocationReceiver$Registration
    String? receiverCode
    short receiverId
```

## `com.threerings.presents.data`
```
class ClientObject : DObject
    Name* username
    DSet<InvocationReceiver.Registration>* receivers
```

## `com.threerings.presents.dobj`
```
class DObject
    int _oid

class OidList
    int[]? _oids
    int _size
```

## `com.threerings.util`
```
class Name
    String? _name
```

## `com.threerings.whirled.data`
```
class SceneModel
    int sceneId
    String? name
    int version
    AuxModel[]* auxModels

class SceneObject : PlaceObject

class ScenePlace : Place
    int sceneId

class SceneUpdate
    int _targetId
    int _targetVersion
```

## `com.threerings.whirled.spot.data`
```
class Cluster
    int x
    int y
    int width
    int height
    int clusterOid

class ClusterObject : DObject
    OidList* occupants

class ModifyPortalsUpdate : SceneUpdate
    Portal[]* portalsRemoved
    Portal[]* portalsAdded

class Portal
    short portalId
    Location* loc
    int targetSceneId
    short targetPortalId

class SceneLocation
    int bodyOid
    Location* loc

class SpotSceneObject : SceneObject
    DSet<SceneLocation>* occupantLocs
    DSet<Cluster>* clusters
```

## `com.whirled.game.data`
```
class BaseGameConfig : GameConfig
    StreamableHashMap<String, Object>* params
    int _gameId
    GameDefinition* _gameDef

abstract class ContentPackParameter : Parameter
    String? mediaURL

class GameContentOwnership
    int gameId
    byte type
    String? ident
    int count

abstract class GameData
    String? ident
    String? name
    String? mediaURL

abstract class GameDefinition
    String? ident
    String? controller
    String? manager
    String? digest
    MatchConfig* match
    Parameter[]* params
    String? server

class ItemData : GameData

class ItemPackParameter : ContentPackParameter

class LevelData : GameData
    boolean premium

class LevelPackParameter : ContentPackParameter
    boolean premium

abstract class MatchConfig

class TableMatchConfig : MatchConfig
    int minSeats
    int startSeats
    int maxSeats
    boolean isPartyGame

class ThaneGameConfig : BaseGameConfig

class TrophyData : GameData

class UserCookie
    int playerId
    byte[]? cookie

class WhirledGameConfig : BaseGameConfig

class WhirledGameObject : GameObject
    int roundId
    int controllerId
    Name* turnHolder
    DSet<UserCookie>* userCookies
    GameData[]* gameData
    int agentState
    WhirledGameMarshaller* whirledGameService
    ContentMarshaller* contentService
    PrizeMarshaller* prizeService
    PropertySpaceMarshaller* propertyService
    WhirledGameMessageMarshaller* messageService
    // followed by its properties, after the fields of any subclass

class WhirledGameOccupantInfo : OccupantInfo
    boolean initialized

class WhirledPlayerObject : BodyObject
    DSet<GameContentOwnership>* gameContent
```

# Enums
All of these are sent as the byte shown.

### `com.threerings.msoy.group.data.all.GroupMembership$Rank`
`NON_MEMBER` 0, `MEMBER` 1, `MANAGER` 2

### `com.threerings.msoy.item.data.all.Item$UsedAs`
`NOTHING` 0, `FURNITURE` 1, `AVATAR` 2, `PET` 3, `BACKGROUND` 4

### `com.threerings.msoy.item.data.all.ItemFlag$Kind`
`MATURE` 0, `COPYRIGHT` 1, `STOLEN` 2, `UNATTRIBUTED` 3, `SCAM` 4, `BROKEN` 5

### `com.threerings.msoy.item.data.all.MsoyItemType`
`OCCUPANT` -1, `NOT_A_TYPE` 0, `PHOTO` 1, `DOCUMENT` 2, `FURNITURE` 3, `_DEPRECATED_GAME` 4, `AVATAR` 5, `PET` 6, `AUDIO` 7, `VIDEO` 8, `DECOR` 9, `TOY` 10, `LEVEL_PACK` 11, `ITEM_PACK` 12, `TROPHY_SOURCE` 13, `PRIZE` 14, `PROP` 15, `LAUNCHER` 16

### `com.threerings.msoy.money.data.all.Currency`
`COINS` 0, `BARS` 1, `BLING` 2

