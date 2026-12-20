# Game Play

## What the game is about

UCSB Chemistry Professor Mattanjah de Vries designed this game for use in his course CHEM 123 at UCSB, a GE course in Environmental Chemistry.

The game is a simulation of the "Tragedy of the Commons", a notion that comes from the field of economics, and that is ofen mentioned in discussions around shared resources.  

The narrative is this:

* A number of farmers are raising dairy cattle.
* The farmers get profits from milking the cows and selling the milk.
* All farmers live near a common pasture that they share ("The Commons")
* The commons can only support a finite number of cows
* Once the cows grazing in the field gets larger than what the field can support, cows health deteriorates
* Everything is fine as long as all farmers "cooperate" to keep the size of the total herd under control
* But each farmer has a profit motive to increase the number of cows
* The question is: what strategy is best here for  individual farmers, or for the communinity of farmers?
* Playing the game helps students explore these questions.
  
This story of the tragedy of the commons comes up in discussions related to environment, since the air we breathe, and our sources of water can be considered "shared resources" in the same way that the "commons" functions.



## Basics
- Admins can view all users that login to the website under the admin/users page. 
- Admins can create, view, edit, and destroy commons
    - commons have params (name, user starting balance, cow price, milk price and start date, end date?)
    - Each "commons" is a single instance of the game, with separate players, etc.
    - Different "commons" do not interact with one another.
- Users can join commons; joining a commons is how you join a game.
- Users can visit commons they are part of to see how their cows are doing.
    - Each user starts the game with their indvidual wealth equal to the default set in the commons
    - Users can buy and sell cows as much as their individual wealth allows (see "Herds" below)
    - Users' cows are milked daily, and they receive a profit based on how many cows they have and how healthy the cows are

## Herds

A farmer's cows are kept in herds. A herd is a group of cows that share one health value, from 0 to 100. Cows are not stored one by one.

### Buying

- Each purchase makes one new herd, of the size the farmer chooses (at least 1 cow), with health 100.
- The cost for each cow is the cow price plus the purchase fee. The purchase is refused if the farmer cannot afford all of the cows.
- The play page lists the farmer's herds as "Herd #1", "Herd #2" and so on, each with its number of cows and its health. Herds are numbered in the order the farmer bought them. A number is not used again after its herd is gone, so if Herd #2 is sold or dies out, the next herd bought is Herd #3.

### Selling

- The farmer chooses how many cows to sell from each herd.
- Each cow sells for the cow price multiplied by its herd's health as a percentage, minus the selling fee: `cowPrice * health / 100 - sellingFee`. For example, with a cow price of $100 and a selling fee of $5, a cow from a herd at health 60 sells for $55.
- A herd with no cows left is removed.

### A farmer's totals

Each farmer also has a number of cows and a cow health. Both are worked out from the farmer's herds:

- Number of cows: the total over the farmer's herds.
- Cow health: the average health of the herds, weighted by the number of cows in each. For example, 2 cows at health 100 and 3 cows at health 40 give a cow health of (2 × 100 + 3 × 40) / 5 = 64. A farmer with no cows has cow health 100.

These totals are what Farm Stats, the play page background, the leaderboard and instructor reports show. The game-wide figures on the dashboard are built from them, and milking uses them.

## Strategies

There are different strategies that the Admin can set for updating the cow health; these can be found in the `strategies` part of the backend java code.

## Scheduled Events

At set times each day, the app runs jobs on every game that is in progress, that is, from the start of its starting date to the end of its last date. The times below are the defaults, in Pacific time. Each can be changed with an environment variable (see `src/main/resources/application.properties`).

### Milking (every day at 4am)

Each farmer's wealth goes up by

```
number of cows × (cow health / 100) × milk price
```

using the farmer's totals. This is the same amount as adding up, for each herd, `cows × (health / 100) × milk price`.

### Cow health update (midnight and noon)

1. The total number of cows in the game is compared with the game's effective capacity: the larger of the carrying capacity and (capacity per user × number of farmers).
2. If the total is over the effective capacity, the game's "above capacity" strategy is used. Otherwise its "below capacity" strategy is used.
3. The strategy is applied to each herd separately, starting from that herd's own health. The result is kept between 0 and 100.

So two herds that belong to one farmer can have different health: for example, a herd that has been through several updates over capacity, and a herd bought today.

### Cow deaths (part of the cow health update)

Right after a herd's health is updated:

- A herd at health 0 loses all of its cows.
- In a herd with health below 30, each cow has a 1 in 100 chance of dying.
- A herd with no cows left is removed.

The cows that died are added to the farmer's "Cow Deaths" count, and the farmer's totals are worked out again.

### Game statistics (midnight, 6am, noon and 6pm)

For each game, the total number of cows, the average cow health and the capacity are recorded. The charts on the dashboard are drawn from these records.

The code for these jobs, and for their schedule, is in the `jobs` part of the backend code.

## Manually Triggering Events

**For testing purposes, or for a special game plan, admins can run these jobs at any time.**

This is done on the Admin Manage Jobs page.

An instructor can run jobs too, but only on games that they own. The Manage Jobs page in the Instructor menu offers the jobs that work on a single game, and lists the jobs that the instructor started. Jobs that work on every game, such as recording game statistics, are for admins only.

The Manage Jobs page also has **Set Cow Health for a Specific Game**. It sets the health of every herd in one game to a value from 0 to 100. A farmer with no cows stays at cow health 100. The job does not kill cows itself: herds set to health 0 lose their cows at the next cow health update, unless the strategy raises their health first.

## Other Features

There is a chat feature built into the game, which an admin can turn on or off for each game.

- On a computer, there's a chat icon at the lower right hand corner of the play page. Click on it to open and close the chat.
- On a phone or a tablet (any screen less than 992 pixels wide), the chat is a card at the bottom of the play page, below Your Herds. It is always open.

## Other Notes

Cows are not stored one by one in the database. Originally each farmer had only a number of cows and one cow health, so all of a farmer's cows were equally healthy and died together. Cows are now grouped into herds (see "Herds" above), so that cows bought at different times can have different health, and so that cows can die a few at a time.

Instructor reports, with each farmer's wealth, number of cows and cow health, are made by running the Instructor Report job on the Manage Jobs page. An admin can see the reports on every game, and an instructor the reports on games that they own.
