import{n as e}from"./rolldown-runtime-DkW27tQK.js";import{n as t,t as n}from"./HerdList-DJJtGuTe.js";import{n as r,t as i}from"./herdFixtures-2R8jglt5.js";var a,o,s,c,l,u,d,f;function p(){return(p=e((()=>{t(),r(),a={title:`components/Game/HerdList`,component:n,args:{onRetry:()=>{}}},o={args:{herds:i.severalHerds}},s={args:{herds:i.herdsAtEveryHealth}},c={args:{herds:[i.severalHerds[0]]}},l={args:{herds:[]}},u={args:{isLoading:!0}},d={args:{isError:!0}},f=[`SeveralHerds`,`HerdsAtEveryHealth`,`OneHerd`,`Empty`,`Loading`,`Error`],o.parameters={...o.parameters,docs:{...o.parameters?.docs,source:{originalSource:`{
  args: {
    herds: herdFixtures.severalHerds
  }
}`,...o.parameters?.docs?.source}}},s.parameters={...s.parameters,docs:{...s.parameters?.docs,source:{originalSource:`{
  args: {
    herds: herdFixtures.herdsAtEveryHealth
  }
}`,...s.parameters?.docs?.source}}},c.parameters={...c.parameters,docs:{...c.parameters?.docs,source:{originalSource:`{
  args: {
    herds: [herdFixtures.severalHerds[0]]
  }
}`,...c.parameters?.docs?.source}}},l.parameters={...l.parameters,docs:{...l.parameters?.docs,source:{originalSource:`{
  args: {
    herds: []
  }
}`,...l.parameters?.docs?.source}}},u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`{
  args: {
    isLoading: true
  }
}`,...u.parameters?.docs?.source}}},d.parameters={...d.parameters,docs:{...d.parameters?.docs,source:{originalSource:`{
  args: {
    isError: true
  }
}`,...d.parameters?.docs?.source}}}})))()}p();export{l as Empty,d as Error,s as HerdsAtEveryHealth,u as Loading,c as OneHerd,o as SeveralHerds,f as __namedExportsOrder,a as default};