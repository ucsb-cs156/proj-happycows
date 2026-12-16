import{n as e}from"./rolldown-runtime-DkW27tQK.js";import{n as t,t as n}from"./herdFixtures-BR67pY92.js";import{n as r,t as i}from"./SellHerdsModal-mJWiLWhQ.js";var a,o,s,c,l,u;function d(){return(d=e((()=>{r(),t(),{action:a}=__STORYBOOK_MODULE_ACTIONS__,o={title:`components/Game/SellHerdsModal`,component:i,args:{isOpen:!0,game:{cowPrice:100,sellingFee:2},onClose:a(`onClose`),onSell:a(`onSell`)}},s={args:{herds:n.severalHerds}},c={args:{herds:[n.severalHerds[0]]}},l={args:{herds:[]}},u=[`SeveralHerds`,`OneHerd`,`NoHerds`],s.parameters={...s.parameters,docs:{...s.parameters?.docs,source:{originalSource:`{
  args: {
    herds: herdFixtures.severalHerds
  }
}`,...s.parameters?.docs?.source}}},c.parameters={...c.parameters,docs:{...c.parameters?.docs,source:{originalSource:`{
  args: {
    herds: [herdFixtures.severalHerds[0]]
  }
}`,...c.parameters?.docs?.source}}},l.parameters={...l.parameters,docs:{...l.parameters?.docs,source:{originalSource:`{
  args: {
    herds: []
  }
}`,...l.parameters?.docs?.source}}}})))()}d();export{l as NoHerds,c as OneHerd,s as SeveralHerds,u as __namedExportsOrder,o as default};