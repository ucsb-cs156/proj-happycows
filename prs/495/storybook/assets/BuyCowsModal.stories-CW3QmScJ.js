import{a as e,n as t}from"./rolldown-runtime-DkW27tQK.js";import{t as n}from"./react-B6tGW3fj.js";import{t as r}from"./jsx-runtime-ATHzeHXA.js";import{n as i,t as a}from"./BuyCowsModal-BbR-2g6c.js";var o,s,c,l,u,d;function f(){return(f=t((()=>{o=e(n()),i(),s=r(),c={title:`components/Game/BuyCowsModal`,component:a},l=e=>{let[t,n]=o.useState(!0),r=(t,r)=>{console.log(`Buy ${r} cows for farmer:`,t),e.onBuy(t,r),n(!1)};return(0,s.jsx)(a,{...e,isOpen:t,onClose:()=>n(!1),onBuy:r})},u=l.bind({}),u.args={number:1,farmer:{username:`testuser`,gameId:1}},d=[`BuyCows`],u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`args => {
  const [isOpen, setIsOpen] = React.useState(true);
  const onBuy = (farmer, num) => {
    console.log(\`Buy \${num} cows for farmer:\`, farmer);
    args.onBuy(farmer, num);
    setIsOpen(false);
  };
  return <BuyCowsModal {...args} isOpen={isOpen} onClose={() => setIsOpen(false)} onBuy={onBuy} />;
}`,...u.parameters?.docs?.source}}}})))()}f();export{u as BuyCows,d as __namedExportsOrder,c as default};