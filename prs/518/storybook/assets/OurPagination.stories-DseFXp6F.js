import{a as e,n as t}from"./rolldown-runtime-DkW27tQK.js";import{t as n}from"./react-B6tGW3fj.js";import{t as r}from"./jsx-runtime-ATHzeHXA.js";import{n as i,t as a}from"./OurPagination-BsxxKGYU.js";var o,s,c,l,u,d,f,p;function m(){return(m=t((()=>{o=e(n()),i(),s=r(),c={title:`components/Utils/OurPagination`,component:a},l=e=>{let[t,n]=(0,o.useState)(e.currentActivePage);return(0,s.jsx)(a,{...e,currentActivePage:t,updateActivePage:n})},u=l.bind({}),u.args={currentActivePage:1,totalPages:5},d=l.bind({}),d.args={currentActivePage:10,totalPages:20},f=l.bind({}),f.args={currentActivePage:1,totalPages:0},p=[`FivePages`,`TwentyPages`,`NoResults`],u.parameters={...u.parameters,docs:{...u.parameters?.docs,source:{originalSource:`args => {
  const [page, setPage] = useState(args.currentActivePage);
  return <OurPagination {...args} currentActivePage={page} updateActivePage={setPage} />;
}`,...u.parameters?.docs?.source}}},d.parameters={...d.parameters,docs:{...d.parameters?.docs,source:{originalSource:`args => {
  const [page, setPage] = useState(args.currentActivePage);
  return <OurPagination {...args} currentActivePage={page} updateActivePage={setPage} />;
}`,...d.parameters?.docs?.source}}},f.parameters={...f.parameters,docs:{...f.parameters?.docs,source:{originalSource:`args => {
  const [page, setPage] = useState(args.currentActivePage);
  return <OurPagination {...args} currentActivePage={page} updateActivePage={setPage} />;
}`,...f.parameters?.docs?.source}}}})))()}m();export{u as FivePages,f as NoResults,d as TwentyPages,p as __namedExportsOrder,c as default};