import{a as e,n as t}from"./rolldown-runtime-DkW27tQK.js";import{t as n}from"./react-B6tGW3fj.js";import{t as r}from"./jsx-runtime-ATHzeHXA.js";import{n as i,t as a}from"./gameFixtures-DaZoFzsl.js";import{n as o,t as s}from"./GameSelect-CdEMboMT.js";var c,l,u,d,f,p;function m(){return(m=t((()=>{c=e(n()),o(),i(),l=r(),u={title:`components/Game/GameSelect`,component:s},d=e=>{let[t,n]=c.useState(e.selectedGame),r=(t,r)=>{n(t),e.handleGameSelection(t,r)};return(0,l.jsx)(s,{...e,selectedGame:t,handleGameSelection:r})},f=d.bind({}),f.args={game:a.threeGame,handleGameSelection:(e,t)=>console.log(`Selected game: ${t} (ID: ${e})`),testid:`GameSelect`},p=[`ThreeGames`],f.parameters={...f.parameters,docs:{...f.parameters?.docs,source:{originalSource:`args => {
  const [selectedGame, setSelectedGame] = React.useState(args.selectedGame);
  const handleGameSelection = (gameId, gameName) => {
    setSelectedGame(gameId);
    args.handleGameSelection(gameId, gameName);
  };
  return <GameSelect {...args} selectedGame={selectedGame} handleGameSelection={handleGameSelection} />;
}`,...f.parameters?.docs?.source}}}})))()}m();export{f as ThreeGames,p as __namedExportsOrder,u as default};