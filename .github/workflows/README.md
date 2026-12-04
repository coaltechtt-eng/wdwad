# Donut Auction (Fabric, Minecraft 26.2)

## Get the .jar without installing anything
1. Make a free account at github.com, click + > New repository (name it anything), then "uploading an existing file".
2. Unzip this project and drag EVERYTHING in (including the hidden .github folder) into the page, then Commit.
3. Open the Actions tab > "build" > wait ~3 minutes for the green check.
4. Click the finished run > Artifacts > download "donut-auction-jar". Inside is your mod .jar
   (use the one that does NOT end in -sources). Put it in your mods folder with Fabric API.

## Use
Press Right Shift -> search/click an item -> set seconds + minimum -> Start Auction.
Bids are counted from chat lines like `Name paid you $amount`; edit PAY_PATTERN in AuctionState.java if needed.
